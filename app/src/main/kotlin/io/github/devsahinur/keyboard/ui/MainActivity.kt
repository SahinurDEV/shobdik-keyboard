package io.github.devsahinur.keyboard.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import io.github.devsahinur.keyboard.settings.Prefs
import io.github.devsahinur.keyboard.ui.theme.TypeNovaTheme

/** Every screen of the companion app. The argument is kept as text so the stack survives rotation. */
sealed class Route(val key: String, val arg: String? = null) {
    data object Home : Route("home")
    data object Onboarding : Route("onboarding")
    data object Layouts : Route("layouts")
    data object Themes : Route("themes")
    class ThemeEditor(id: String?) : Route("theme_editor", id)
    data object Typing : Route("typing")
    data object Feel : Route("feel")
    data object Gestures : Route("gestures")
    data object Privacy : Route("privacy")
    data object About : Route("about")
    data object Customize : Route("customize")
    class KeyEditor(id: String) : Route("key_editor", id)
    data object Toolbar : Route("toolbar")
    data object Backup : Route("backup")

    companion object {
        fun from(key: String, arg: String?): Route = when (key) {
            "onboarding" -> Onboarding; "layouts" -> Layouts; "themes" -> Themes
            "theme_editor" -> ThemeEditor(arg); "typing" -> Typing; "feel" -> Feel; "gestures" -> Gestures
            "privacy" -> Privacy; "about" -> About; "customize" -> Customize
            "key_editor" -> KeyEditor(arg ?: "en_qwerty"); "toolbar" -> Toolbar; "backup" -> Backup
            else -> Home
        }

        val stackSaver = Saver<List<Route>, List<String>>(
            save = { stack -> stack.map { it.key + "|" + (it.arg ?: "") } },
            restore = { saved -> saved.map { val (k, a) = it.split("|", limit = 2); from(k, a.ifEmpty { null }) } },
        )
    }
}

class MainActivity : ComponentActivity() {

    private val requested = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = Prefs(this)
        if (savedInstanceState == null) requested.value = intent?.getStringExtra(EXTRA_SCREEN)
        setContent {
            TypeNovaTheme {
                App(prefs)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        requested.value = intent.getStringExtra(EXTRA_SCREEN)
    }

    @Composable
    private fun App(prefs: Prefs) {
        val start = if (prefs.onboardingDone || KeyboardStatus.isSelected(this)) Route.Home else Route.Onboarding
        val stackState = rememberSaveable(stateSaver = Route.stackSaver) { mutableStateOf(listOf(start)) }
        var stack by stackState

        // The keyboard's toolbar can open a screen directly.
        requested.value?.let { screen ->
            requested.value = null
            val target = when (screen) {
                "theme" -> Route.Themes
                "clipboard" -> Route.Privacy
                "customize" -> Route.Customize
                else -> null
            }
            if (target != null) stack = listOf(Route.Home, target)
        }

        fun go(r: Route) { stack = stack + r }
        fun back() { if (stack.size > 1) stack = stack.dropLast(1) else finish() }
        BackHandler(enabled = stack.size > 1) { back() }

        when (val r = stack.last()) {
            Route.Home -> HomeScreen(prefs, ::go)
            Route.Onboarding -> OnboardingScreen(prefs) { stack = listOf(Route.Home) }
            Route.Layouts -> LayoutsScreen(prefs, ::back) { go(Route.KeyEditor(it)) }
            Route.Themes -> ThemesScreen(prefs, ::back) { go(Route.ThemeEditor(it)) }
            is Route.ThemeEditor -> ThemeEditorScreen(prefs, r.arg, ::back)
            Route.Typing -> TypingScreen(prefs, ::back)
            Route.Feel -> FeelScreen(prefs, ::back)
            Route.Gestures -> GesturesScreen(prefs, ::back)
            Route.Privacy -> PrivacyScreen(prefs, ::back)
            Route.About -> AboutScreen(::back)
            Route.Customize -> CustomizeScreen(::go, ::back)
            is Route.KeyEditor -> KeyEditorScreen(r.arg ?: "en_qwerty", ::back)
            Route.Toolbar -> ToolbarScreen(prefs, ::back)
            Route.Backup -> BackupScreen(::back)
        }
    }

    companion object {
        const val EXTRA_SCREEN = "screen"
    }
}

