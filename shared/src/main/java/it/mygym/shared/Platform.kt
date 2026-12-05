package it.mygym.shared

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import com.google.android.gms.wearable.DataItem
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.PutDataRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.tasks.await

private const val TAG = "MyGym"

/** Wrapper minimale sul Wear Data Layer. */
object DataLayer {
    suspend fun put(context: Context, path: String, json: String) {
        try {
            val req = PutDataMapRequest.create(path).apply {
                dataMap.putString("json", json)
                dataMap.putLong("ts", System.currentTimeMillis())
            }.asPutDataRequest().setUrgent()
            Wearable.getDataClient(context).putDataItem(req).await()
        } catch (e: Exception) {
            Log.w(TAG, "put $path fallito", e)
        }
    }

    suspend fun read(context: Context, path: String): String? = try {
        val uri = Uri.Builder().scheme(PutDataRequest.WEAR_URI_SCHEME).path(path).build()
        val buffer = Wearable.getDataClient(context).getDataItems(uri).await()
        try {
            buffer.map { DataMapItem.fromDataItem(it).dataMap }
                .maxByOrNull { it.getLong("ts") }
                ?.getString("json")
        } finally {
            buffer.release()
        }
    } catch (e: Exception) {
        Log.w(TAG, "read $path fallito", e)
        null
    }

    fun jsonOf(item: DataItem): String? = DataMapItem.fromDataItem(item).dataMap.getString("json")

    suspend fun sendToAll(context: Context, path: String) {
        try {
            val nodes = Wearable.getNodeClient(context).connectedNodes.await()
            val client = Wearable.getMessageClient(context)
            nodes.forEach { client.sendMessage(it.id, path, ByteArray(0)).await() }
        } catch (e: Exception) {
            Log.w(TAG, "message $path fallito", e)
        }
    }

    suspend fun connectedNodeNames(context: Context): List<String> = try {
        Wearable.getNodeClient(context).connectedNodes.await().map { it.displayName }
    } catch (e: Exception) {
        emptyList()
    }
}

/** Sveglia esatta a fine recupero: vibra anche con app in background o schermo spento. */
object RestAlarm {
    private const val REQ = 4711

    fun sync(context: Context, restEndsAt: Long?) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(
            context, REQ, Intent(context, RestAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (restEndsAt == null || restEndsAt <= System.currentTimeMillis()) {
            am.cancel(pi)
            return
        }
        val canExact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        try {
            if (canExact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, restEndsAt, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, restEndsAt, pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, restEndsAt, pi)
        }
    }
}

class RestAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Haptics.restOver(context)
}

object Haptics {
    private const val PREFS = "mygym_prefs"
    private const val KEY = "rest_vibration"

    fun isEnabled(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, true)
    fun setEnabled(context: Context, enabled: Boolean) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, enabled).apply()

    fun restOver(context: Context) {
        if (isEnabled(context)) vibrate(context, longArrayOf(0, 500, 200, 500, 200, 800))
    }

    private fun vibrate(context: Context, pattern: LongArray) {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }
        if (vibrator == null || !vibrator.hasVibrator()) return
        val effect = VibrationEffect.createWaveform(pattern, -1)
        if (Build.VERSION.SDK_INT >= 33) {
            vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
        }
    }
}
