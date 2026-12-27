package com.mechatools.app.feature.calculators

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mechatools.app.ui.components.MechaCard
import com.mechatools.app.ui.components.MechaTopBar
import com.mechatools.app.ui.components.ReadoutTile
import com.mechatools.app.ui.theme.*
import java.util.Locale

@Composable
fun OhmsLedCalcScreen(onBack: () -> Unit) {
    // Ohm's Law
    var voltage by remember { mutableStateOf("24") }
    var resistance by remember { mutableStateOf("1000") }

    val vVal = voltage.toDoubleOrNull() ?: 0.0
    val rVal = resistance.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 1.0
    val iAmps = vVal / rVal
    val pWatts = vVal * iAmps

    // LED Series Resistor
    var vsLed by remember { mutableStateOf("24") }
    var vfLed by remember { mutableStateOf("2.0") }
    var ifMa by remember { mutableStateOf("20") }

    val vs = vsLed.toDoubleOrNull() ?: 0.0
    val vf = vfLed.toDoubleOrNull() ?: 0.0
    val iLedA = (ifMa.toDoubleOrNull() ?: 20.0) / 1000.0
    val rLed = if (vs > vf && iLedA > 0.0) (vs - vf) / iLedA else 0.0
    val pLedR = if (vs > vf && iLedA > 0.0) (vs - vf) * iLedA else 0.0

    Scaffold(
        containerColor = MechaBg,
        topBar = {
            MechaTopBar(
                title = "Ohm's Law & LED Resistor",
                subtitle = "3.3V • 5V • 12V • 24V PLC",
                onBack = onBack
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MechaCard {
                Text("OHM'S LAW & POWER (V, R → I, P)", style = MaterialTheme.typography.labelMedium, color = MechaCyan)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = voltage,
                        onValueChange = { voltage = it },
                        label = { Text("Voltage (V)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = resistance,
                        onValueChange = { resistance = it },
                        label = { Text("Resistance (Ω)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReadoutTile("Current", String.format(Locale.US, "%.2f", iAmps * 1000.0), "mA", MechaCyan, Modifier.weight(1f))
                    ReadoutTile("Power", String.format(Locale.US, "%.3f", pWatts), "W", MechaAmber, Modifier.weight(1f))
                }
            }

            MechaCard {
                Text("LED SERIES RESISTOR (QUICK SUPPLY PRESETS)", style = MaterialTheme.typography.labelMedium, color = MechaEmerald)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("3.3", "5", "12", "24").forEach { preset ->
                        FilterChip(
                            selected = vsLed == preset,
                            onClick = { vsLed = preset },
                            label = { Text("${preset}V") }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = vsLed, onValueChange = { vsLed = it }, label = { Text("Vs (V)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = vfLed, onValueChange = { vfLed = it }, label = { Text("Vf (V)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = ifMa, onValueChange = { ifMa = it }, label = { Text("If (mA)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReadoutTile("Resistor R", String.format(Locale.US, "%.1f", rLed), "Ω", MechaEmerald, Modifier.weight(1f))
                    ReadoutTile("Min Rating", String.format(Locale.US, "%.2f", pLedR * 2.0), "W (2x)", MechaAmber, Modifier.weight(1f))
                }
            }
        }
    }
}
