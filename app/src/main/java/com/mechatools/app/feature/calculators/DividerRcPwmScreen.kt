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
import kotlin.math.PI

@Composable
fun DividerRcPwmScreen(onBack: () -> Unit) {
    // Voltage Divider
    var vin by remember { mutableStateOf("12") }
    var r1 by remember { mutableStateOf("10000") }
    var r2 by remember { mutableStateOf("3300") }

    val vinD = vin.toDoubleOrNull() ?: 0.0
    val r1D = r1.toDoubleOrNull() ?: 0.0
    val r2D = r2.toDoubleOrNull() ?: 0.0
    val vout = if (r1D + r2D > 0.0) vinD * r2D / (r1D + r2D) else 0.0

    // RC Filter
    var rcR by remember { mutableStateOf("10000") }
    var rcCuf by remember { mutableStateOf("0.1") }
    val rVal = rcR.toDoubleOrNull() ?: 0.0
    val cFarad = (rcCuf.toDoubleOrNull() ?: 0.0) * 1e-6
    val fc = if (rVal > 0.0 && cFarad > 0.0) 1.0 / (2.0 * PI * rVal * cFarad) else 0.0
    val tauMs = rVal * cFarad * 1000.0

    // PWM Duty/Bit Converter
    var pwmBits by remember { mutableIntStateOf(8) }
    var pwmDutyPct by remember { mutableFloatStateOf(50f) }
    val maxCounts = (1 shl pwmBits) - 1
    val rawCount = ((pwmDutyPct / 100f) * maxCounts).toInt()

    Scaffold(
        containerColor = MechaBg,
        topBar = {
            MechaTopBar(
                title = "Divider, RC Filter & PWM",
                subtitle = "SIGNAL CONDITIONING & TIMERS",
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
                Text("VOLTAGE DIVIDER (ADC LEVEL SHIFTING)", style = MaterialTheme.typography.labelMedium, color = MechaCyan)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = vin, onValueChange = { vin = it }, label = { Text("Vin (V)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = r1, onValueChange = { r1 = it }, label = { Text("R1 (Ω)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = r2, onValueChange = { r2 = it }, label = { Text("R2 (Ω)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                ReadoutTile("Output Vout", String.format(Locale.US, "%.3f", vout), "V", MechaCyan, Modifier.fillMaxWidth())
            }

            MechaCard {
                Text("RC LOW-PASS / HIGH-PASS FILTER", style = MaterialTheme.typography.labelMedium, color = MechaEmerald)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = rcR, onValueChange = { rcR = it }, label = { Text("R (Ω)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = rcCuf, onValueChange = { rcCuf = it }, label = { Text("C (µF)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReadoutTile("Cutoff fc", String.format(Locale.US, "%.2f", fc), "Hz", MechaEmerald, Modifier.weight(1f))
                    ReadoutTile("Time Const τ", String.format(Locale.US, "%.2f", tauMs), "ms", MechaAmber, Modifier.weight(1f))
                }
            }

            MechaCard {
                Text("PWM DUTY CYCLE / BIT CONVERTER", style = MaterialTheme.typography.labelMedium, color = MechaAmber)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(8, 10, 12, 16).forEach { bits ->
                        FilterChip(selected = pwmBits == bits, onClick = { pwmBits = bits }, label = { Text("$bits-bit") })
                    }
                }
                Slider(value = pwmDutyPct, onValueChange = { pwmDutyPct = it }, valueRange = 0f..100f)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReadoutTile("Duty Cycle", String.format(Locale.US, "%.1f", pwmDutyPct), "%", MechaAmber, Modifier.weight(1f))
                    ReadoutTile("Raw Value", "$rawCount", "/ $maxCounts", MechaCyan, Modifier.weight(1f))
                }
            }
        }
    }
}
