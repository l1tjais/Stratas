package com.l1tjais.stratas.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.update.Release

/** Reminds you that a new version is ready, with what's new in it. */
@Composable
fun UpdateDialog(release: Release, onUpdate: () -> Unit, onLater: () -> Unit) {
    AlertDialog(
        onDismissRequest = onLater,
        icon = { Icon(Icons.Outlined.SystemUpdate, null, tint = Stratas.colors.rose) },
        title = { Text("A new version is ready", style = MaterialTheme.typography.titleLarge, color = Stratas.colors.text) },
        containerColor = Stratas.colors.card,
        shape = RoundedCornerShape(28.dp),
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Stratas ${release.versionName}",
                    style = MaterialTheme.typography.titleSmall,
                    color = Stratas.colors.subtext,
                )
                Spacer(Modifier.height(8.dp))
                NotesText(release.notes)
            }
        },
        confirmButton = { AccentButton("Update now", onUpdate) },
        dismissButton = { SoftButton("Later", onLater) },
    )
}

/** Shows plain-English notes. Lines starting with "#" are headings, "-" are bullets. */
@Composable
fun NotesText(notes: String) {
    notes.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
        when {
            line.startsWith("#") -> {
                Spacer(Modifier.height(8.dp))
                Text(line.trimStart('#', ' '), style = MaterialTheme.typography.titleSmall, color = Stratas.colors.text)
            }
            line.startsWith("-") || line.startsWith("*") ->
                Text("•  " + line.drop(1).trim(), style = MaterialTheme.typography.bodyMedium, color = Stratas.colors.subtext)
            else -> Text(line, style = MaterialTheme.typography.bodyMedium, color = Stratas.colors.subtext)
        }
        Spacer(Modifier.height(4.dp))
    }
}
