package it.mygym.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionEngineTest {

    private fun newSession(): ActiveSession {
        val catalog = SessionFactory.catalog(Programs.mass, emptyList())
        return SessionFactory.start(catalog.routines.first(), now = 1_000)
    }

    @Test
    fun startingWeightsArePrefilled() {
        val s = newSession()
        assertEquals("squat", s.exercises[0].exerciseId)
        assertEquals(80.0, s.exercises[0].sets[0].weight, 0.0)
        assertEquals(6, s.exercises[0].sets[0].reps)
    }

    @Test
    fun completingSetStartsRestAndIsIdempotent() {
        val s = newSession()
        var env = SessionEngine.apply(SessionEnvelope(), StartWorkout("a1", 1_000, s), now = 1_000)
        val done = UpdateSet("a2", 2_000, s.id, 0, 0, 82.5, 7, true)
        env = SessionEngine.apply(env, done, now = 2_000)
        val again = SessionEngine.apply(env, done, now = 3_000)
        assertEquals(env, again)
        val set = env.session!!.exercises[0].sets[0]
        assertTrue(set.done)
        assertEquals(82.5, set.weight, 0.0)
        assertEquals(2_000 + 180_000L, env.session!!.restEndsAt)
    }

    @Test
    fun pendingActionsAreReappliedOnTopOfAuthoritativeState() {
        val s = newSession()
        val env = SessionEngine.apply(SessionEnvelope(), StartWorkout("a1", 1_000, s), now = 1_000)
        val pending = listOf(UpdateSet("w1", 5_000, s.id, 1, 0, 40.0, 8, true))
        val view = SessionEngine.view(env, pending)
        assertTrue(view!!.exercises[1].sets[0].done)
        // Una volta confermata dal telefono, l'azione non viene applicata due volte.
        val confirmed = SessionEngine.apply(env, pending[0], now = 6_000)
        assertEquals(confirmed.session, SessionEngine.view(confirmed, pending))
    }

    @Test
    fun finishProducesRecordAndProgression() {
        val s = newSession()
        var env = SessionEngine.apply(SessionEnvelope(), StartWorkout("a1", 1_000, s))
        // Squat: 4 serie al massimo del range (8) -> la prossima volta +2,5 kg.
        repeat(4) { i -> env = SessionEngine.apply(env, UpdateSet("u$i", 2_000L + i, s.id, 0, i, 80.0, 8, true)) }
        val record = SessionEngine.toRecord(env.session!!, 10_000)
        assertNotNull(record)
        env = SessionEngine.apply(env, FinishWorkout("f", 10_000, s.id))
        assertNull(env.session)

        val next = SessionFactory.catalog(Programs.mass, listOf(record!!))
        assertEquals("mass_b", next.nextRoutineId)
        val squat = next.routines.first().exercises.first().sets.first()
        assertEquals(82.5, squat.weight, 0.0)
        assertTrue(squat.progressed)
        assertEquals(80.0, squat.prevWeight!!, 0.0)
    }

    @Test
    fun actionsRoundTripThroughJson() {
        val s = newSession()
        val list = listOf(StartWorkout("a", 1, s), UpdateSet("b", 2, s.id, 0, 0, 80.0, 8, true), SkipRest("c", 3, s.id))
        assertEquals(list, Codec.decodeActions(Codec.encodeActions(list)))
        assertEquals(list[1], Codec.decodeAction(Codec.encode(list[1])))
    }
}
