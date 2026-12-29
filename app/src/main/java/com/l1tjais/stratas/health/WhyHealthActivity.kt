package com.l1tjais.stratas.health

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.limits.LimitsTheme
import com.l1tjais.stratas.ui.AccentButton
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.StratasCard

/** Health Connect shows this when you ask why Stratas wants your health data. */
class WhyHealthActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            LimitsTheme {
                val c = Stratas.colors
                Column(
                    Modifier.fillMaxSize().background(c.background).windowInsetsPadding(WindowInsets.safeDrawing)
                        .verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text("Stratas and your health data", style = MaterialTheme.typography.headlineSmall, color = c.text)
                    StratasCard {
                        WHY.forEach { line ->
                            Text(line, style = MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.padding(vertical = 6.dp))
                        }
                    }
                    AccentButton("Got it", { finish() }, Modifier.fillMaxWidth())
                }
            }
        }
    }

    companion object {
        val WHY = listOf(
            "Stratas reads your steps, sleep, weight and workouts so you don't have to type them in.",
            "It only reads. It never writes to Samsung Health or anywhere else.",
            "What it reads stays on this phone. Nothing is sent to anyone.",
            "Turn off anything you like here, and Stratas keeps working: you can always log by hand.",
        )
    }
}
