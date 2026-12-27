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
fun StepperGearScreen(onBack: () -> Unit) {
    // Stepper Steps/mm
    var isBelt by remember { mutableStateOf(true) }
    var stepsPerRev by remember { mutableStateOf("200") }
    var microsteps by remember { mutableStateOf("16") }
    var beltPitchMm by remember { mutableStateOf("2.0") } // GT2
    var pulleyTeeth by remember { mutableStateOf("20") }
    var leadMm by remember { mutableStateOf("8.0") } // T8 leadscrew

    val spr = stepsPerRev.toDoubleOrNull() ?: 200.0
    val ms = microsteps.toDoubleOrNull() ?: 16.0
    val stepsPerMm = if (isBelt) {
        val pitch = beltPitchMm.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 2.0
        val teeth = pulleyTeeth.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 20.0
        (spr * ms) / (pitch * teeth)
    } else {
        val lead = leadMm.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 8.0
        (spr * ms) / lead
    }

    // Gear Ratio
    var zDriver by remember { mutableStateOf("16") }
    var zDriven by remember { mutableStateOf("48") }
    var inputRpm by remember { mutableStateOf("1500") }
    val z1 = zDriver.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 1.0
    val z2 = zDriven.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 1.0
    val ratio = z2 / z1
    val outRpm = (inputRpm.toDoubleOrNull() ?: 0.0) / ratio

    Scaffold(
        containerColor = MechaBg,
        topBar = {
            MechaTopBar(
                title = "Stepper & Gear Ratio",
                subtitle = "MOTION CONTROL & CNC",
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
                Text("STEPPER MOTOR STEPS / mm", style = MaterialTheme.typography.labelMedium, color = MechaPurple)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = isBelt, onClick = { isBelt = true }, label = { Text("Timing Belt") })
                    FilterChip(selected = !isBelt, onClick = { isBelt = false }, label = { Text("Leadscrew") })
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = stepsPerRev, onValueChange = { stepsPerRev = it }, label = { Text("Steps/Rev") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = microsteps, onValueChange = { microsteps = it }, label = { Text("Microstep") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                if (isBelt) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = beltPitchMm, onValueChange = { beltPitchMm = it }, label = { Text("Pitch (mm)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = pulleyTeeth, onValueChange = { pulleyTeeth = it }, label = { Text("Pulley Teeth") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                } else {
                    OutlinedTextField(value = leadMm, onValueChange = { leadMm = it }, label = { Text("Lead (mm/rev)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(10.dp))
                ReadoutTile("Steps / mm", String.format(Locale.US, "%.2f", stepsPerMm), "steps/mm", MechaPurple, Modifier.fillMaxWidth())
            }

            MechaCard {
                Text("GEAR RATIO & OUTPUT RPM", style = MaterialTheme.typography.labelMedium, color = MechaCyan)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = zDriver, onValueChange = { zDriver = it }, label = { Text("Driver Z1") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = zDriven, onValueChange = { zDriven = it }, label = { Text("Driven Z2") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = inputRpm, onValueChange = { inputRpm = it }, label = { Text("In RPM") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReadoutTile("Gear Ratio", String.format(Locale.US, "%.2f:1", ratio), "", MechaAmber, Modifier.weight(1f))
                    ReadoutTile("Output RPM", String.format(Locale.US, "%.1f", outRpm), "RPM", MechaCyan, Modifier.weight(1f))
                }
            }
        }
    }
}
