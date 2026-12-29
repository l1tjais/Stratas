package com.l1tjais.stratas.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.BuildConfig

/** Shows the plain-English notes for this version. Lines starting with "#" are headings, "-" are bullets. */
@Composable
fun WhatsNewDialog(notes: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Nice") } },
        title = { Text("What's new in ${BuildConfig.VERSION_NAME}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                notes.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
                    when {
                        line.startsWith("#") -> {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                line.trimStart('#', ' '),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        line.startsWith("-") || line.startsWith("*") ->
                            Text("•  " + line.drop(1).trim(), style = MaterialTheme.typography.bodyMedium)
                        else -> Text(line, style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        },
    )
}
