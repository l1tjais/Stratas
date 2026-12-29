package com.l1tjais.stratas

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import com.l1tjais.stratas.ui.WhatsNewDialog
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
            StratasTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val state by Updater.state.collectAsStateWithLifecycle()
                    var showNotes by remember { mutableStateOf(showAfterUpdate) }
                    HomeScreen(
                        updateState = state,
                        onCheckForUpdates = { checkForUpdates() },
                        onAllowInstalls = { Updater.openInstallPermissionSettings(this) },
                        onShowWhatsNew = { showNotes = true },
                    )
                    if (showNotes) WhatsNewDialog(notes) { showNotes = false }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Every time the app opens (or you come back from the "allow updates" screen), look for a new version.
        val s = Updater.state.value
        if (s !is UpdateState.Downloading && s !is UpdateState.Installing) checkForUpdates()
    }

    private fun checkForUpdates() {
        lifecycleScope.launch { Updater.checkAndInstall(applicationContext) }
    }

    /** True right after an update, so you see what changed. Not on the very first install. */
    private fun shouldShowWhatsNew(): Boolean {
        val prefs = getSharedPreferences("app", Context.MODE_PRIVATE)
        val lastSeen = prefs.getInt("last_seen_version", 0)
        prefs.edit().putInt("last_seen_version", BuildConfig.VERSION_CODE).apply()
        return lastSeen in 1 until BuildConfig.VERSION_CODE
    }
}
