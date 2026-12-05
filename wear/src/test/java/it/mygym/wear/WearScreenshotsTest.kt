package it.mygym.wear

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Schermate del Pixel Watch 2 (384×384 px, rotondo) in docs/screenshots/orologio. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w192dp-h192dp-round-xhdpi")
class WearScreenshotsTest {
    @get:Rule val rule = createComposeRule()

    private val history = SampleData.history()
    private val session = SampleData.activeSession(history)

    private fun shot(name: String, content: @Composable () -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            Box(Modifier.fillMaxSize().background(Color.White)) {
                Box(Modifier.fillMaxSize().clip(CircleShape).background(Color.Black)) { WearTheme(content) }
            }
        }
        rule.mainClock.advanceTimeBy(1_000)
        rule.onRoot().captureRoboImage("../docs/screenshots/orologio/$name.png")
    }

    @Test fun w1_home() = shot("1_home") { HomeScreen(null, SampleData.catalog(history), onStart = {}, onResume = {}) }

    @Test fun w2_seduta() = shot("2_seduta") { WorkoutScreen(session, onExercise = {}, onRest = {}, onFinish = {}) }

    @Test fun w3_esercizio() = shot("3_esercizio") { ExerciseScreen(session, 0, onSet = {}, onRest = {}) }

    @Test fun w4_serie() = shot("4_serie") { SetEditorScreen(session, 0, session.exercises[0].sets.lastIndex, onClose = {}) }

    @Test fun w5_recupero() = shot("5_recupero") { RestScreen(session, onDone = {}) }

    @Test fun w6_fine() = shot("6_fine") { FinishScreen(session, onSave = {}, onDiscard = {}, onBack = {}) }
}
