package com.l1tjais.stratas.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.BuildConfig

/** Shows the plain-English notes for this version after an update. */
@Composable
fun WhatsNewDialog(notes: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { AccentButton("Nice", onDismiss) },
        title = { Text("What's new in ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleLarge, color = Stratas.colors.text) },
        containerColor = Stratas.colors.card,
        shape = RoundedCornerShape(28.dp),
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                NotesText(notes)
            }
        },
    )
}
