package it.mygym.wear

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.wear.ongoing.OngoingActivity
import androidx.wear.ongoing.Status
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.WearableListenerService
import it.mygym.shared.ActiveSession
import it.mygym.shared.DataLayer
import it.mygym.shared.WearPaths

/** Riceve dal telefono la sessione autorevole e le schede. */
class WearListenerService : WearableListenerService() {
    override fun onDataChanged(events: DataEventBuffer) {
        WearStore.init(applicationContext)
        events.forEach { ev ->
            if (ev.type != DataEvent.TYPE_CHANGED) return@forEach
            val json = DataLayer.jsonOf(ev.dataItem) ?: return@forEach
            when (ev.dataItem.uri.path) {
                WearPaths.SESSION -> WearStore.onSession(json)
                WearPaths.ROUTINES -> WearStore.onCatalog(json)
            }
        }
    }
}

/**
 * Servizio in primo piano + Ongoing Activity durante l'allenamento: l'app resta
 * raggiungibile con un tocco dal quadrante e non viene chiusa tra una serie e l'altra.
 */
class WorkoutService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val now = System.currentTimeMillis()
        val startedAt = intent?.getLongExtra(EXTRA_STARTED, now) ?: now
        val title = intent?.getStringExtra(EXTRA_TITLE) ?: "Allenamento"
        val notification = buildNotification(title, startedAt)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        return START_NOT_STICKY
    }

    private fun buildNotification(title: String, startedAt: Long): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Allenamento in corso", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val builder = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(it.mygym.shared.R.drawable.ic_mygym)
            .setContentTitle(title)
            .setContentText("Allenamento in corso")
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(open)

        val zero = SystemClock.elapsedRealtime() - (System.currentTimeMillis() - startedAt)
        val status = Status.Builder()
            .addTemplate("#time#")
            .addPart("time", Status.StopwatchPart(zero))
            .build()
        OngoingActivity.Builder(applicationContext, NOTIFICATION_ID, builder)
            .setStaticIcon(it.mygym.shared.R.drawable.ic_mygym)
            .setTouchIntent(open)
            .setStatus(status)
            .build()
            .apply(applicationContext)
        return builder.build()
    }

    companion object {
        private const val CHANNEL = "workout"
        private const val NOTIFICATION_ID = 1001
        private const val EXTRA_STARTED = "startedAt"
        private const val EXTRA_TITLE = "title"

        @Volatile private var runningFor: String? = null

        fun sync(context: Context, s: ActiveSession?) {
            if (s == null) {
                if (runningFor != null) {
                    runningFor = null
                    context.stopService(Intent(context, WorkoutService::class.java))
                }
                return
            }
            if (runningFor == s.id) return
            try {
                context.startForegroundService(
                    Intent(context, WorkoutService::class.java)
                        .putExtra(EXTRA_STARTED, s.startedAt)
                        .putExtra(EXTRA_TITLE, s.routineName),
                )
                runningFor = s.id
            } catch (e: Exception) {
                // Avvio dal background non consentito: riprova quando si apre l'app.
                Log.w("MyGym", "Impossibile avviare WorkoutService", e)
            }
        }
    }
}
