package it.mygym.app

import android.app.Application
import android.os.Looper
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import it.mygym.app.data.HistoryRepository
import it.mygym.app.data.SessionRepository
import it.mygym.app.ui.ActiveWorkoutScreen
import it.mygym.app.ui.EditorScreen
import it.mygym.app.ui.EditorState
import it.mygym.app.ui.LibraryScreen
import it.mygym.app.ui.ProfileScreen
import it.mygym.app.ui.RoutineDetailScreen
import it.mygym.app.ui.MainScreen
import it.mygym.app.ui.MyGymTheme
import it.mygym.app.ui.NutritionScreen
import it.mygym.app.ui.ThemeMode
import it.mygym.app.ui.WorkoutDetailScreen
import it.mygym.shared.Programs
import it.mygym.shared.SessionEnvelope
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Genera le schermate in docs/screenshots/telefono con dati di esempio. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
abstract class ScreenshotsBase(private val mode: ThemeMode, private val dir: String) {
    @get:Rule val rule = createComposeRule()

    private val history = SampleData.history()

    @Suppress("UNCHECKED_CAST")
    private fun <T> seed(owner: Any, field: String, value: T) {
        val f = owner.javaClass.getDeclaredField(field).apply { isAccessible = true }
        (f.get(owner) as MutableStateFlow<T>).value = value
    }

    private fun viewModel(withSession: Boolean): AppViewModel {
        val vm = AppViewModel(ApplicationProvider.getApplicationContext<Application>())
        shadowOf(Looper.getMainLooper()).idle()
        seed(HistoryRepository, "_workouts", history)
        seed(SessionRepository, "_envelope", if (withSession) SessionEnvelope(SampleData.activeSession(history)) else SessionEnvelope())
        shadowOf(Looper.getMainLooper()).idle()
        return vm
    }

    private fun settle() {
        rule.mainClock.advanceTimeBy(600)
        shadowOf(Looper.getMainLooper()).idle()
        rule.mainClock.advanceTimeBy(600)
    }

    private fun shot(name: String) {
        settle()
        rule.onRoot().captureRoboImage("$dir/$name.png")
    }

    private fun tab(label: String) {
        rule.onAllNodesWithText(label).onFirst().performClick()
    }

    private fun main(withSession: Boolean = false) {
        val vm = viewModel(withSession)
        rule.mainClock.autoAdvance = false
        rule.setContent { MyGymTheme(mode) { MainScreen(vm) } }
    }

    @Test fun s01_allenamento() { main(); shot("01_allenamento") }

    @Test fun s02_inCorso() {
        val vm = viewModel(true)
        val s = SessionRepository.envelope.value.session!!
        rule.mainClock.autoAdvance = false
        rule.setContent { MyGymTheme(mode) { ActiveWorkoutScreen(s, vm, onBack = {}) } }
        shot("02_allenamento_in_corso")
    }

    @Test fun s03_bannerInCorso() { main(withSession = true); tab("Storico"); shot("03_storico") }

    @Test fun s04_dettaglio() {
        rule.mainClock.autoAdvance = false
        rule.setContent { MyGymTheme(mode) { WorkoutDetailScreen(history[1], history, onBack = {}, onDelete = {}) } }
        shot("04_dettaglio_seduta")
    }

    @Test fun s05_progressi() { main(); tab("Progressi"); shot("05_progressi") }

    @Test fun s06_nutrizione() { main(); tab("Nutrizione"); shot("06_nutrizione") }

    @Test fun s08_profilo() { main(); tab("Profilo"); shot("08_profilo") }

    @Test fun s09_editor() {
        val p = Programs.mass
        val state = EditorState().apply { load(p, p.routines.first().id); expanded = 1 }
        rule.mainClock.autoAdvance = false
        rule.setContent { MyGymTheme(mode) { EditorScreen(state, p, p.routines.first().id, {}, {}, {}) } }
        shot("09_modifica_scheda")
    }

    @Test fun s12_dettaglioScheda() {
        val vm = viewModel(false)
        val r = vm.catalog.value.routines.first { it.routineId == vm.catalog.value.nextRoutineId }
        rule.mainClock.autoAdvance = false
        rule.setContent { MyGymTheme(mode) { RoutineDetailScreen(r, true, history.first().startedAt, false, {}, {}, {}) } }
        shot("12_dettaglio_scheda")
    }

    @Test fun s10_libreria() {
        rule.mainClock.autoAdvance = false
        rule.setContent { MyGymTheme(mode) { LibraryScreen(replace = false, onBack = {}, onDone = {}) } }
        shot("10_libreria_esercizi")
        tab("Macchine")
        tab("Dorso")
        shot("13_libreria_macchine")
    }
}

class ScreenshotsLightTest : ScreenshotsBase(ThemeMode.LIGHT, "../docs/screenshots/telefono")
class ScreenshotsDarkTest : ScreenshotsBase(ThemeMode.DARK, "../docs/screenshots/telefono-scuro")

/** Pagina intera della guida alimentare (schermo molto alto). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h4200dp-xxhdpi")
class NutritionFullPageTest {
    @get:Rule val rule = createComposeRule()

    private fun vm(): AppViewModel {
        val vm = AppViewModel(ApplicationProvider.getApplicationContext<Application>())
        shadowOf(Looper.getMainLooper()).idle()
        return vm
    }

    @Test fun s07_nutrizioneCompleta() {
        val vm = vm()
        rule.mainClock.autoAdvance = false
        rule.setContent { MyGymTheme(ThemeMode.DARK) { NutritionScreen(vm) } }
        rule.mainClock.advanceTimeBy(1_000)
        rule.onRoot().captureRoboImage("../docs/screenshots/telefono-scuro/07_guida_alimentare_completa.png")
    }

    @Test fun s11_profiloCompleto() {
        val vm = vm()
        rule.mainClock.autoAdvance = false
        rule.setContent { MyGymTheme(ThemeMode.DARK) { ProfileScreen(vm) } }
        rule.mainClock.advanceTimeBy(1_000)
        rule.onRoot().captureRoboImage("../docs/screenshots/telefono-scuro/11_profilo_completo.png")
    }
}
