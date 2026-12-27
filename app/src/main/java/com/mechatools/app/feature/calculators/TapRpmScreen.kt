package com.mechatools.app.feature.calculators

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mechatools.app.ui.components.MechaTopBar
import com.mechatools.app.ui.components.ReadoutTile
import com.mechatools.app.ui.theme.*
import java.util.Locale

@Composable
fun TapRpmScreen(onBack: () -> Unit) {
    var tapTimes by remember { mutableStateOf<List<Long>>(emptyList()) }

    val intervalsMs = remember(tapTimes) {
        if (tapTimes.size < 2) emptyList()
        else tapTimes.zipWithNext { a, b -> (b - a).toDouble() }
    }
    val avgMs = if (intervalsMs.isNotEmpty()) intervalsMs.average() else 0.0
    val freqHz = if (avgMs > 0.0) 1000.0 / avgMs else 0.0
    val rpm = freqHz * 60.0

    Scaffold(
        containerColor = MechaBg,
        topBar = {
            MechaTopBar(
                title = "Tap-to-RPM / Cycle Time",
                subtitle = "MANUAL TACHOMETER & STROKE TIMER",
                onBack = onBack
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ReadoutTile("Speed", String.format(Locale.US, "%.1f", rpm), "RPM", MechaAmber, Modifier.weight(1f))
                ReadoutTile("Frequency", String.format(Locale.US, "%.2f", freqHz), "Hz", MechaCyan, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ReadoutTile("Cycle Time", String.format(Locale.US, "%.0f", avgMs), "ms", MechaEmerald, Modifier.weight(1f))
                ReadoutTile("Taps", "${tapTimes.size}", "cnt", MechaTextPrimary, Modifier.weight(1f))
            }

            Spacer(Modifier.weight(1f))

            Button(
                onClick = {
                    val now = System.currentTimeMillis()
                    val last = tapTimes.lastOrNull()
                    tapTimes = if (last != null && now - last > 5000L) {
                        listOf(now)
                    } else {
                        (tapTimes + now).takeLast(12)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MechaCyan)
            ) {
                Text("TAP ON EACH CYCLE / ROTATION", color = MechaBg, fontSize = 18.sp)
            }

            OutlinedButton(
                onClick = { tapTimes = emptyList() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("RESET")
            }
        }
    }
}
