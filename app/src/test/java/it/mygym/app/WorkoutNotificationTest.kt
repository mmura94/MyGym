package it.mygym.app

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import it.mygym.app.data.WorkoutNotification
import it.mygym.shared.ActiveSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** La notifica della schermata di blocco si costruisce e si apre nei suoi stati. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WorkoutNotificationTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val nm = app.getSystemService(NotificationManager::class.java)

    private fun session(): ActiveSession = SampleData.activeSession(SampleData.history())

    private fun posted(): Notification = shadowOf(nm).allNotifications.single()

    private fun texts(v: View): List<String> = when (v) {
        is ViewGroup -> (0 until v.childCount).flatMap { texts(v.getChildAt(it)) }
        is TextView -> listOf(v.text.toString())
        else -> emptyList()
    }

    /** Apre i layout come farebbe il sistema: fallisce se contengono qualcosa di non ammesso. */
    private fun inflate(n: Notification): Pair<List<String>, List<String>> {
        val small = texts(n.contentView.apply(app, FrameLayout(app)))
        val big = texts(n.bigContentView.apply(app, FrameLayout(app)))
        return small to big
    }

    @Test fun serieDaFare() {
        val s = session().copy(restEndsAt = null)
        val ex = s.exercises.first { e -> e.sets.any { !it.done } }
        WorkoutNotification.update(app, s)
        val n = posted()
        assertEquals(Notification.VISIBILITY_PUBLIC, n.visibility)
        assertTrue(n.flags and Notification.FLAG_ONGOING_EVENT != 0)
        val (small, big) = inflate(n)
        assertTrue(small.toString(), ex.name in small && "Fatta" in small)
        assertTrue(big.toString(), ex.name in big && big.any { it.startsWith("DA FARE · SERIE") } && big.any { it.endsWith(" kg") } && big.any { it.endsWith(" rip.") })
    }

    @Test fun recuperoInCorso() {
        val s = session().copy(restEndsAt = System.currentTimeMillis() + 72_000, restTotalSec = 120)
        WorkoutNotification.update(app, s)
        val (small, big) = inflate(posted())
        assertTrue(small.toString(), "Recupero" in small && "Salta" in small && small.any { it.startsWith("Poi: ") })
        assertTrue(big.toString(), "RECUPERO" in big && "di 2:00" in big && "+15 s" in big)
    }

    @Test fun recuperoScadutoMostraLaSerie() {
        WorkoutNotification.update(app, session().copy(restEndsAt = System.currentTimeMillis() - 1_000))
        assertTrue("Fatta" in inflate(posted()).first)
    }

    @Test fun tutteLeSerieFatte() {
        val s = session().let { x -> x.copy(restEndsAt = null, exercises = x.exercises.map { e -> e.copy(sets = e.sets.map { it.copy(done = true) }) }) }
        WorkoutNotification.update(app, s)
        assertNull(posted().bigContentView)
    }

    @Test fun senzaSessioneSparisce() {
        WorkoutNotification.update(app, session())
        WorkoutNotification.update(app, null)
        assertTrue(shadowOf(nm).allNotifications.isEmpty())
    }
}
