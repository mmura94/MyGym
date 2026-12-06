package it.mygym.app.data

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.widget.RemoteViews
import it.mygym.app.MainActivity
import it.mygym.app.R
import it.mygym.shared.Actions
import it.mygym.shared.ActiveSession
import it.mygym.shared.ExerciseEntry
import it.mygym.shared.Fmt
import it.mygym.shared.SetEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Notifica fissa dell'allenamento in corso, visibile anche nella schermata di blocco.
 * Durante il recupero mostra il conto alla rovescia; altrimenti la prossima serie da fare,
 * con peso e ripetizioni modificabili e il pulsante per segnarla come fatta.
 * Non c'è un servizio dedicato: la notifica viene ridisegnata a ogni cambio di stato
 * ([SessionRepository]) e a fine recupero da una sveglia.
 */
object WorkoutNotification {
    private const val CHANNEL = "workout"
    private const val ID = 4712
    private const val REQ_REFRESH = 4713
    private const val REST_STEP_SEC = 15

    const val ACTION_REFRESH = "it.mygym.app.notif.REFRESH"
    const val ACTION_KG_DOWN = "it.mygym.app.notif.KG_DOWN"
    const val ACTION_KG_UP = "it.mygym.app.notif.KG_UP"
    const val ACTION_REPS_DOWN = "it.mygym.app.notif.REPS_DOWN"
    const val ACTION_REPS_UP = "it.mygym.app.notif.REPS_UP"
    const val ACTION_DONE = "it.mygym.app.notif.DONE"
    const val ACTION_REST_MINUS = "it.mygym.app.notif.REST_MINUS"
    const val ACTION_REST_PLUS = "it.mygym.app.notif.REST_PLUS"
    const val ACTION_SKIP = "it.mygym.app.notif.SKIP"

    const val EXTRA_SESSION = "session"
    const val EXTRA_EX = "ex"
    const val EXTRA_SET = "set"

    /** Prima serie non ancora spuntata, nell'ordine della scheda. */
    private class Next(val exIndex: Int, val setIndex: Int, val ex: ExerciseEntry, val set: SetEntry)

    private fun next(s: ActiveSession): Next? {
        s.exercises.forEachIndexed { e, ex ->
            val i = ex.sets.indexOfFirst { !it.done }
            if (i >= 0) return Next(e, i, ex, ex.sets[i])
        }
        return null
    }

    fun cancel(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(ID)
        scheduleRefresh(context, null)
    }

    /** Mostra, aggiorna o toglie la notifica in base alla sessione. */
    fun update(context: Context, session: ActiveSession?) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (session == null) {
            cancel(context)
            return
        }
        val now = System.currentTimeMillis()
        val restLeft = (session.restEndsAt ?: 0) - now
        val resting = restLeft > 500
        scheduleRefresh(context, if (resting) session.restEndsAt else null)
        if (!nm.areNotificationsEnabled()) return
        ensureChannel(nm)

        val n = next(session)
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = Notification.Builder(context, CHANNEL)
            .setSmallIcon(it.mygym.shared.R.drawable.ic_mygym)
            .setSubText(session.routineName)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setLocalOnly(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_WORKOUT)
            // Nell'intestazione: da quanto dura l'allenamento.
            .setWhen(session.startedAt)
            .setShowWhen(true)
            .setUsesChronometer(true)

        val nextLine = n?.let { "${it.ex.name} · ${Fmt.setLabel(it.ex, it.set)}" }
        when {
            resting -> {
                val base = SystemClock.elapsedRealtime() + restLeft
                val small = RemoteViews(context.packageName, R.layout.notif_rest_small)
                val big = RemoteViews(context.packageName, R.layout.notif_rest_big)
                listOf(small, big).forEach { v ->
                    v.setChronometerCountDown(R.id.timer, true)
                    v.setChronometer(R.id.timer, base, null, true)
                    v.setTextViewText(R.id.next, if (nextLine != null) "Poi: $nextLine" else "Era l'ultima serie")
                    v.setOnClickPendingIntent(R.id.skip, action(context, ACTION_SKIP, session, n))
                }
                big.setTextViewText(R.id.total, "di ${Fmt.clock(session.restTotalSec * 1000L)}")
                big.setOnClickPendingIntent(R.id.rest_minus, action(context, ACTION_REST_MINUS, session, n))
                big.setOnClickPendingIntent(R.id.rest_plus, action(context, ACTION_REST_PLUS, session, n))
                builder.setContentTitle("Recupero")
                    .setContentText(nextLine?.let { "Poi: $it" })
                    .setStyle(Notification.DecoratedCustomViewStyle())
                    .setCustomContentView(small)
                    .setCustomBigContentView(big)
            }
            n != null -> {
                val setOf = "Serie ${n.setIndex + 1} di ${n.ex.sets.size}"
                val small = RemoteViews(context.packageName, R.layout.notif_set_small)
                val big = RemoteViews(context.packageName, R.layout.notif_set_big)
                small.setTextViewText(R.id.name, n.ex.name)
                small.setTextViewText(R.id.detail, "$setOf · ${Fmt.setLabel(n.ex, n.set)}")
                big.setTextViewText(R.id.label, "DA FARE · ${setOf.uppercase()}")
                big.setTextViewText(R.id.prev, if (n.set.prevWeight != null && n.set.prevReps != null) "Prec. ${Fmt.prevLabel(n.set)}" else "")
                big.setTextViewText(R.id.name, n.ex.name)
                big.setTextViewText(R.id.kg_value, (if (n.ex.bodyweight) "+" else "") + "${Fmt.kg(n.set.weight)} kg")
                big.setTextViewText(R.id.reps_value, "${n.set.reps} rip.")
                big.setOnClickPendingIntent(R.id.kg_minus, action(context, ACTION_KG_DOWN, session, n))
                big.setOnClickPendingIntent(R.id.kg_plus, action(context, ACTION_KG_UP, session, n))
                big.setOnClickPendingIntent(R.id.reps_minus, action(context, ACTION_REPS_DOWN, session, n))
                big.setOnClickPendingIntent(R.id.reps_plus, action(context, ACTION_REPS_UP, session, n))
                listOf(small, big).forEach { it.setOnClickPendingIntent(R.id.done, action(context, ACTION_DONE, session, n)) }
                builder.setContentTitle(n.ex.name)
                    .setContentText("$setOf · ${Fmt.setLabel(n.ex, n.set)}")
                    .setStyle(Notification.DecoratedCustomViewStyle())
                    .setCustomContentView(small)
                    .setCustomBigContentView(big)
            }
            else -> builder.setContentTitle("Tutte le serie fatte")
                .setContentText("Apri MyGym per terminare l'allenamento.")
        }
        nm.notify(ID, builder.build())
    }

    private fun ensureChannel(nm: NotificationManager) {
        if (nm.getNotificationChannel(CHANNEL) != null) return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Allenamento in corso", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Recupero e prossima serie, anche nella schermata di blocco"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
    }

    private fun action(context: Context, name: String, s: ActiveSession, n: Next?): PendingIntent {
        val intent = Intent(context, WorkoutNotificationReceiver::class.java)
            .setAction(name)
            .putExtra(EXTRA_SESSION, s.id)
            .putExtra(EXTRA_EX, n?.exIndex ?: -1)
            .putExtra(EXTRA_SET, n?.setIndex ?: -1)
        return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /** A fine recupero la notifica deve passare da sola alla serie da fare. */
    private fun scheduleRefresh(context: Context, restEndsAt: Long?) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(
            context, REQ_REFRESH,
            Intent(context, WorkoutNotificationReceiver::class.java).setAction(ACTION_REFRESH),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (restEndsAt == null) {
            am.cancel(pi)
            return
        }
        val at = restEndsAt + 300
        val canExact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        try {
            if (canExact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    /** Esegue il pulsante premuto sulla notifica. Funziona anche se l'app era stata chiusa dal sistema. */
    suspend fun handle(context: Context, intent: Intent) {
        if (!Cloud.isConfigured(context)) return
        val s = SessionRepository.load()
        if (s == null) {
            cancel(context)
            return
        }
        val name = intent.action
        // Notifica rimasta indietro (altra sessione) o semplice aggiornamento: ridisegna e basta.
        if (name == ACTION_REFRESH || intent.getStringExtra(EXTRA_SESSION) != s.id) {
            SessionRepository.republish(context)
            return
        }
        when (name) {
            ACTION_SKIP -> SessionRepository.dispatch(context, Actions.skipRest(s))
            ACTION_REST_MINUS -> SessionRepository.dispatch(context, Actions.adjustRest(s, -REST_STEP_SEC))
            ACTION_REST_PLUS -> SessionRepository.dispatch(context, Actions.adjustRest(s, REST_STEP_SEC))
            else -> {
                val exIndex = intent.getIntExtra(EXTRA_EX, -1)
                val setIndex = intent.getIntExtra(EXTRA_SET, -1)
                val ex = s.exercises.getOrNull(exIndex)
                val set = ex?.sets?.getOrNull(setIndex)
                // Serie già spuntata nel frattempo (doppio tocco, orologio): nessuna modifica.
                if (ex == null || set == null || set.done) {
                    SessionRepository.republish(context)
                    return
                }
                var weight = set.weight
                var reps = set.reps
                var done = false
                when (name) {
                    ACTION_KG_DOWN -> weight = (weight - ex.step).coerceAtLeast(0.0)
                    ACTION_KG_UP -> weight += ex.step
                    ACTION_REPS_DOWN -> reps = (reps - 1).coerceAtLeast(1)
                    ACTION_REPS_UP -> reps += 1
                    ACTION_DONE -> done = true
                    else -> return
                }
                SessionRepository.dispatch(context, Actions.updateSet(s, exIndex, setIndex, weight, reps, done))
            }
        }
    }
}

class WorkoutNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val pending = goAsync()
        scope.launch {
            try {
                withTimeoutOrNull(9_000) { WorkoutNotification.handle(app, intent) }
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
