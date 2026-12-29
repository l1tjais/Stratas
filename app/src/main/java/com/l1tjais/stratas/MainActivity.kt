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
import com.l1tjais.stratas.ui.HomeScreen
import com.l1tjais.stratas.ui.StratasTheme
import com.l1tjais.stratas.ui.UpdateDialog
import com.l1tjais.stratas.ui.rememberSkyPhase
import com.l1tjais.stratas.ui.WhatsNewDialog
import com.l1tjais.stratas.update.Release
import com.l1tjais.stratas.update.UpdateState
import com.l1tjais.stratas.update.Updater
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val notes = assets.open("whats_new.md").bufferedReader().use { it.readText() }
        val showAfterUpdate = shouldShowWhatsNew()

        setContent {
            val dark = isSystemInDarkTheme()
            val phase = rememberSkyPhase()
            // The sky sits behind the status bar, so its icons follow the sky: dark on a pale sky, light otherwise.
            LaunchedEffect(phase, dark) {
                val clear = android.graphics.Color.TRANSPARENT
                enableEdgeToEdge(
                    statusBarStyle = if (phase.isBright) SystemBarStyle.light(clear, clear) else SystemBarStyle.dark(clear),
                    navigationBarStyle = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear),
                )
            }
            StratasTheme(dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val state by Updater.state.collectAsStateWithLifecycle()
                    var showNotes by remember { mutableStateOf(showAfterUpdate) }
                    // The reminder pops up once per app open; "Later" hides it until next time.
                    var dismissedFor by remember { mutableStateOf<Int?>(null) }
                    val available = (state as? UpdateState.Available)?.release
                    HomeScreen(
                        updateState = state,
                        onCheckForUpdates = { checkForUpdates() },
                        onUpdate = { available?.let { install(it) } },
                        onAllowInstalls = { Updater.openInstallPermissionSettings(this) },
                        onShowWhatsNew = { showNotes = true },
                    )
                    if (showNotes) WhatsNewDialog(notes) { showNotes = false }
                    if (available != null && !showNotes && dismissedFor != available.versionCode) {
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
