package com.mechatools.app.feature.calculators

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.mechatools.app.ui.components.MechaCard
import com.mechatools.app.ui.components.MechaTopBar
import com.mechatools.app.ui.components.ReadoutTile
import com.mechatools.app.ui.theme.*
import java.util.Locale
import kotlin.math.pow

private data class BandColor(val name: String, val digit: Int, val mult: Double, val tol: String?, val color: Color)

private val resistorColors = listOf(
    BandColor("Black", 0, 1.0, null, Color(0xFF1A1A1A)),
    BandColor("Brown", 1, 10.0, "±1%", Color(0xFF6D4C41)),
    BandColor("Red", 2, 100.0, "±2%", Color(0xFFD32F2F)),
    BandColor("Orange", 3, 1_000.0, null, Color(0xFFF57C00)),
    BandColor("Yellow", 4, 10_000.0, null, Color(0xFFFBC02D)),
    BandColor("Green", 5, 100_000.0, "±0.5%", Color(0xFF388E3C)),
    BandColor("Blue", 6, 1_000_000.0, "±0.25%", Color(0xFF1976D2)),
    BandColor("Violet", 7, 10_000_000.0, "±0.1%", Color(0xFF7B1FA2)),
    BandColor("Grey", 8, 100_000_000.0, null, Color(0xFF757575)),
    BandColor("White", 9, 1_000_000_000.0, null, Color(0xFFEEEEEE)),
    BandColor("Gold", -1, 0.1, "±5%", Color(0xFFD4AF37)),
    BandColor("Silver", -1, 0.01, "±10%", Color(0xFFB0BEC5))
)

fun formatOhms(ohms: Double): String = when {
    ohms >= 1_000_000.0 -> String.format(Locale.US, "%.2f MΩ", ohms / 1_000_000.0)
    ohms >= 1_000.0 -> String.format(Locale.US, "%.2f kΩ", ohms / 1_000.0)
    else -> String.format(Locale.US, "%.2f Ω", ohms)
}

private fun decodeSmd(codeRaw: String): String {
    val code = codeRaw.trim().uppercase()
    if (code.isEmpty()) return "--"
    if (code == "0" || code == "00" || code == "000" || code == "0000") return "0 Ω (Jumper)"
    if (code.contains("R")) {
        val v = code.replace("R", ".").toDoubleOrNull() ?: return "Invalid SMD code"
        return formatOhms(v)
    }
    if (code.all { it.isDigit() } && (code.length == 3 || code.length == 4)) {
        val sig = code.dropLast(1).toDouble()
        val exp = code.last().digitToInt()
        return formatOhms(sig * 10.0.pow(exp))
    }
    return "Use 3/4-digit (e.g. 472, 1001) or R (4R7)"
}

@Composable
fun ResistorCalcScreen(onBack: () -> Unit) {
    var isFiveBand by remember { mutableStateOf(false) }
    var b1 by remember { mutableIntStateOf(1) } // Brown
    var b2 by remember { mutableIntStateOf(0) } // Black
    var b3 by remember { mutableIntStateOf(0) } // Black (used in 5-band)
    var multIdx by remember { mutableIntStateOf(2) } // Red (x100)
    var tolIdx by remember { mutableIntStateOf(10) } // Gold (±5%)
    var activeBand by remember { mutableIntStateOf(0) }

    var smdInput by remember { mutableStateOf("472") }

    val ohms = if (isFiveBand) {
        (b1 * 100 + b2 * 10 + b3) * resistorColors[multIdx].mult
    } else {
        (b1 * 10 + b2) * resistorColors[multIdx].mult
    }
    val tolText = resistorColors[tolIdx].tol ?: "±5%"

    Scaffold(
        containerColor = MechaBg,
        topBar = {
            MechaTopBar(
                title = "Resistor & SMD Decoder",
                subtitle = "4-BAND • 5-BAND • SMD CODE",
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !isFiveBand, onClick = { isFiveBand = false; activeBand = 0 }, label = { Text("4-Band") })
                FilterChip(selected = isFiveBand, onClick = { isFiveBand = true; activeBand = 0 }, label = { Text("5-Band") })
            }

            ReadoutTile(
                label = "Decoded Resistance",
                value = formatOhms(ohms),
                unit = tolText,
                accent = MechaAmber,
                modifier = Modifier.fillMaxWidth()
            )

            // Visual resistor body
            MechaCard {
                Text("TAP A BAND TO CHANGE COLOR", style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFD7B98E))
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val bands = if (isFiveBand) listOf(b1, b2, b3, multIdx, tolIdx) else listOf(b1, b2, multIdx, tolIdx)
                    bands.forEachIndexed { idx, colorIdx ->
                        Box(
                            modifier = Modifier
                                .width(22.dp)
                                .fillMaxHeight()
                                .background(resistorColors[colorIdx].color)
                                .border(
                                    width = if (activeBand == idx) 2.5.dp else 0.dp,
                                    color = if (activeBand == idx) MechaCyan else Color.Transparent
                                )
                                .clickable { activeBand = idx }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                val isTolSlot = activeBand == (if (isFiveBand) 4 else 3)
                val isMultSlot = activeBand == (if (isFiveBand) 3 else 2)
                val validIndices = resistorColors.indices.filter { i ->
                    when {
                        isTolSlot -> resistorColors[i].tol != null
                        isMultSlot -> true
                        else -> resistorColors[i].digit >= 0
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    validIndices.chunked(4).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            row.forEach { idx ->
                                val c = resistorColors[idx]
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(c.color)
                                        .border(1.dp, MechaBorder, RoundedCornerShape(6.dp))
                                        .clickable {
                                            if (isFiveBand) {
                                                when (activeBand) {
                                                    0 -> b1 = idx
                                                    1 -> b2 = idx
                                                    2 -> b3 = idx
                                                    3 -> multIdx = idx
                                                    4 -> tolIdx = idx
                                                }
                                            } else {
                                                when (activeBand) {
                                                    0 -> b1 = idx
                                                    1 -> b2 = idx
                                                    2 -> multIdx = idx
                                                    3 -> tolIdx = idx
                                                }
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        c.name.take(3),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (c.name == "White" || c.name == "Yellow" || c.name == "Silver") Color.Black else Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // SMD Decoder
            MechaCard {
                Text("SMD RESISTOR CODE DECODER", style = MaterialTheme.typography.labelMedium, color = MechaCyan)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = smdInput,
                    onValueChange = { smdInput = it },
                    label = { Text("Enter SMD Code (e.g. 472, 1001, 4R7)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                ReadoutTile(
                    label = "SMD Value",
                    value = decodeSmd(smdInput),
                    unit = "",
                    accent = MechaEmerald,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
