package com.l1tjais.stratas

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.l1tjais.stratas.ui.home.MainShell
import com.l1tjais.stratas.ui.home.ShellActions
import com.l1tjais.stratas.ui.home.accent
import com.l1tjais.stratas.data.Board
import com.l1tjais.stratas.ui.StratasTheme
import com.l1tjais.stratas.ui.UpdateDialog
import com.l1tjais.stratas.ui.rememberSkyPhase
import com.l1tjais.stratas.ui.WhatsNewDialog
import com.l1tjais.stratas.update.Release
import com.l1tjais.stratas.update.UpdateState
import com.l1tjais.stratas.update.Updater
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.saveable.rememberSaveable
import com.l1tjais.stratas.data.Answers
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.learn.AppJournal
import com.l1tjais.stratas.ui.InsightsScreen
import com.l1tjais.stratas.ui.IntroScreen
import com.l1tjais.stratas.ui.setup.SetupScreen

/** The screens of the app. */
enum class Screen(val label: String) { Intro("Intro"), Setup("Setup"), Home("Home"), Insights("What I've learned") }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val notes = assets.open("whats_new.md").bufferedReader().use { it.readText() }
        val showAfterUpdate = shouldShowWhatsNew()

        setContent {
            val answers = remember { Answers.get(applicationContext) }
            val dark = when (answers[Q.THEME]) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }
            val phase = rememberSkyPhase()
            // First open: the sunrise intro, then setup. After that, straight home.
            var screen by rememberSaveable {
                mutableStateOf(
                    when {
                        answers.setupDone -> Screen.Home
                        answers[Q.INTRO_SEEN] == null -> Screen.Intro
                        else -> Screen.Setup
                    },
                )
            }
            // The main screen notes its own tabs.
            LaunchedEffect(screen) { if (screen != Screen.Setup && screen != Screen.Home) AppJournal.onScreen(screen.label) }
            // The sky sits behind the status bar, so its icons follow the sky: dark on a pale sky, light otherwise.
            LaunchedEffect(phase, dark) {
                val clear = android.graphics.Color.TRANSPARENT
                enableEdgeToEdge(
                    statusBarStyle = if (phase.isBright) SystemBarStyle.light(clear, clear) else SystemBarStyle.dark(clear),
                    navigationBarStyle = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear),
                )
            }
            val board = remember { Board.get(applicationContext) }
            StratasTheme(dark, board.accent()?.let { if (dark) it.dark else it.light }) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val state by Updater.state.collectAsStateWithLifecycle()
                    var showNotes by remember { mutableStateOf(showAfterUpdate) }
                    // The reminder pops up once per app open; "Later" hides it until next time.
                    var dismissedFor by remember { mutableStateOf<Int?>(null) }
                    val available = (state as? UpdateState.Available)?.release
                    AnimatedContent(
                        targetState = screen,
                        transitionSpec = { fadeIn(tween(500)) togetherWith fadeOut(tween(350)) },
                        label = "screen",
                    ) { s ->
                        when (s) {
                            Screen.Intro -> IntroScreen(onBegin = {
                                answers[Q.INTRO_SEEN] = "yes"
                                screen = Screen.Setup
                            })
                            Screen.Setup -> SetupScreen(
                                answers = answers,
                                onFinish = { screen = Screen.Home },
                                onClose = if (answers.setupDone) ({ screen = Screen.Home }) else null,
                            )
                            Screen.Home -> MainShell(
                                updateState = state,
                                actions = ShellActions(
                                    onCheckForUpdates = { checkForUpdates() },
                                    onUpdate = { available?.let { install(it) } },
                                    onAllowInstalls = { Updater.openInstallPermissionSettings(this@MainActivity) },
                                    onShowWhatsNew = { showNotes = true },
                                    onEditAnswers = { screen = Screen.Setup },
                                ),
                                phase = phase,
                            )
                            Screen.Insights -> InsightsScreen(onBack = { screen = Screen.Home })
                        }
                    }
                    val onHome = screen == Screen.Home
                    if (showNotes && onHome) WhatsNewDialog(notes) { showNotes = false }
                    if (onHome && available != null && !showNotes && dismissedFor != available.versionCode) {
                        UpdateDialog(
                            release = available,
                            onUpdate = { dismissedFor = available.versionCode; install(available) },
                            onLater = { dismissedFor = available.versionCode },
                        )
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        AppJournal.opened()
    }

    override fun onStop() {
        super.onStop()
        AppJournal.closed(applicationContext)
    }

    override fun onResume() {
        super.onResume()
        // Every time the app opens (or you come back from the "allow updates" screen), look for a new version.
        when (val s = Updater.state.value) {
            is UpdateState.Downloading, is UpdateState.Installing -> Unit
            // Back from the "allow updates" screen: carry on with the update.
            is UpdateState.NeedsPermission ->
                if (packageManager.canRequestPackageInstalls()) install(s.release) else checkForUpdates()
            else -> checkForUpdates()
        }
    }

    private fun checkForUpdates() {
        lifecycleScope.launch { Updater.check(applicationContext) }
    }

    private fun install(release: Release) {
        lifecycleScope.launch { Updater.installUpdate(applicationContext, release) }
    }

    /** True right after an update, so you see what changed. Not on the very first install. */
    private fun shouldShowWhatsNew(): Boolean {
        val prefs = getSharedPreferences("app", Context.MODE_PRIVATE)
        val lastSeen = prefs.getInt("last_seen_version", 0)
        prefs.edit().putInt("last_seen_version", BuildConfig.VERSION_CODE).apply()
        return lastSeen in 1 until BuildConfig.VERSION_CODE
    }
}
