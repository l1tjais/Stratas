package com.l1tjais.stratas.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/** The big rounded card every screen is built from. */
@Composable
fun StratasCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = Stratas.colors
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(c.card)
            .border(1.dp, c.line, RoundedCornerShape(28.dp))
            .padding(20.dp),
        content = content,
    )
}

/** Small spaced capitals with a line icon, like "RIGHT NOW". */
@Composable
fun SectionLabel(text: String, icon: ImageVector? = null, color: Color = Stratas.colors.subtext) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (icon != null) Icon(icon, null, tint = color, modifier = Modifier.size(16.dp))
        Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = color)
    }
}

/** The main pill button, in the warm accent color. */
@Composable
fun AccentButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Stratas.colors
    Button(
        onClick = onClick,
        modifier = modifier.height(46.dp),
        shape = RoundedCornerShape(23.dp),
        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.onAccent),
        contentPadding = PaddingValues(horizontal = 22.dp),
        elevation = null,
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

/** The quiet pill button next to it. */
@Composable
fun SoftButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Stratas.colors
    Button(
        onClick = onClick,
        modifier = modifier.height(46.dp),
        shape = RoundedCornerShape(23.dp),
        colors = ButtonDefaults.buttonColors(containerColor = c.chip, contentColor = c.text),
        contentPadding = PaddingValues(horizontal = 20.dp),
        elevation = null,
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

/** A rounded square holding a line icon, used at the start of list rows. */
@Composable
fun IconTile(icon: ImageVector, tint: Color) {
    Row(
        Modifier
            .size(42.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Stratas.colors.chip),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp)) }
}
