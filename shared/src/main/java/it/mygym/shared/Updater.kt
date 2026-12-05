package it.mygym.shared

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Aggiornamento automatico senza Play Store.
 *
 * Le build vengono pubblicate nel branch [UPDATES_BRANCH] del repository pubblico [UPDATES_REPO]
 * (vedi scripts/publish-update.ps1): latest.json descrive l'ultima versione di telefono e orologio. L'app lo legge, scarica l'APK,
 * ne verifica lo SHA-256 e lo installa con PackageInstaller (stessa firma → aggiornamento sul posto,
 * i dati restano).
 */
object Updater {
    const val UPDATES_REPO = "mmura94/MyGym"
    const val UPDATES_BRANCH = "updates"
    private const val MANIFEST_URL = "https://raw.githubusercontent.com/$UPDATES_REPO/$UPDATES_BRANCH/latest.json"

    enum class Target { PHONE, WEAR }

    @Serializable
    data class UpdateFile(val versionCode: Int, val versionName: String, val url: String, val sha256: String? = null, val size: Long = 0)

    @Serializable
    data class Manifest(val notes: String = "", val phone: UpdateFile? = null, val wear: UpdateFile? = null)

    data class Available(val file: UpdateFile, val notes: String)

    sealed interface State {
        data object Idle : State
        data class Downloading(val progress: Float) : State
        data object Installing : State
        data class Failed(val message: String) : State
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    fun currentVersionCode(context: Context): Long {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
    }

    fun currentVersionName(context: Context): String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"

    /** Restituisce l'aggiornamento disponibile, o null se sei già all'ultima versione o la rete non risponde. */
    suspend fun check(context: Context, target: Target): Available? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL("$MANIFEST_URL?t=${System.currentTimeMillis() / 60_000}").openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000; readTimeout = 8_000; useCaches = false
            }
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            val m = MyGymJson.decodeFromString<Manifest>(text)
            val f = if (target == Target.PHONE) m.phone else m.wear
            f?.takeIf { it.versionCode > currentVersionCode(context) }?.let { Available(it, m.notes) }
        }.getOrNull()
    }

    /** Su telefono serve il permesso "Installa app sconosciute" per MyGym (una volta sola). */
    fun canInstall(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }

    suspend fun downloadAndInstall(context: Context, update: Available) = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val installer = app.packageManager.packageInstaller
        var sessionId = -1
        try {
            _state.value = State.Downloading(0f)
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(app.packageName)
                // Da Android 12, se MyGym ha installato la versione precedente, l'aggiornamento non chiede conferma.
                if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
            sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                val conn = (URL(update.file.url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000; readTimeout = 30_000
                }
                val total = conn.contentLengthLong.takeIf { it > 0 } ?: update.file.size
                val digest = MessageDigest.getInstance("SHA-256")
                session.openWrite("mygym.apk", 0, if (total > 0) total else -1).use { out ->
                    conn.inputStream.use { input ->
                        val buf = ByteArray(64 * 1024)
                        var done = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            digest.update(buf, 0, n)
                            done += n
                            if (total > 0) _state.value = State.Downloading((done.toFloat() / total).coerceIn(0f, 1f))
                        }
                    }
                    session.fsync(out)
                }
                val sha = digest.digest().joinToString("") { "%02x".format(it) }
                val expected = update.file.sha256
                if (expected != null && !expected.equals(sha, ignoreCase = true)) {
                    session.abandon()
                    _state.value = State.Failed("Download corrotto, riprova.")
                    return@withContext
                }
                _state.value = State.Installing
                val intent = Intent(app, UpdateReceiver::class.java)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                session.commit(PendingIntent.getBroadcast(app, sessionId, intent, flags).intentSender)
            }
        } catch (t: Throwable) {
            if (sessionId >= 0) runCatching { installer.abandonSession(sessionId) }
            _state.value = State.Failed(t.localizedMessage ?: "Aggiornamento non riuscito.")
        }
    }

    internal fun onResult(status: Int, message: String?) {
        _state.value = when (status) {
            PackageInstaller.STATUS_SUCCESS -> State.Idle
            PackageInstaller.STATUS_PENDING_USER_ACTION -> State.Installing
            PackageInstaller.STATUS_FAILURE_ABORTED -> State.Idle
            else -> State.Failed(message ?: "Installazione non riuscita (codice $status).")
        }
    }

    fun reset() { _state.value = State.Idle }
}

/** Riceve l'esito dell'installazione; se Android chiede conferma, apre la sua schermata. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            val confirm = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
            else @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_INTENT)
            confirm?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(confirm) }
        }
        Updater.onResult(status, intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE))
    }
}
