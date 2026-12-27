package com.mechatools.app.feature.calculators

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.mechatools.app.ui.components.MechaCard
import com.mechatools.app.ui.components.MechaTopBar
import com.mechatools.app.ui.components.ReadoutTile
import com.mechatools.app.ui.theme.*
import java.util.Locale
import kotlin.math.pow

internal data class BandColor(val name: String, val digit: Int, val mult: Double, val tol: String?, val color: Color)

internal val resistorColors = listOf(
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
private fun RealisticResistorCanvas(
    bands: List<Int>,
    isFiveBand: Boolean,
    activeBand: Int,
    onSelectBand: (Int) -> Unit
) {
    // 4-band = Carbon film beige, 5-band = Metal film precision blue
    val bodyTop = if (isFiveBand) Color(0xFF4FC3F7) else Color(0xFFF3DEC0)
    val bodyMid = if (isFiveBand) Color(0xFF1976D2) else Color(0xFFD7B584)
    val bodyBot = if (isFiveBand) Color(0xFF0D47A1) else Color(0xFF8D6E48)

    val bandFractions = if (isFiveBand) {
        listOf(0.24f, 0.35f, 0.46f, 0.58f, 0.74f)
    } else {
        listOf(0.26f, 0.40f, 0.54f, 0.73f)
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .pointerInput(bands.size) {
                detectTapGestures { offset ->
                    val tapFrac = offset.x / size.width.toFloat()
                    var bestIdx = 0
                    var bestDist = Float.MAX_VALUE
                    bandFractions.forEachIndexed { idx, frac ->
                        val d = kotlin.math.abs(tapFrac - frac)
                        if (d < bestDist) {
                            bestDist = d
                            bestIdx = idx
                        }
                    }
                    onSelectBand(bestIdx)
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val cy = h / 2f

        // 1. Metallic 3D axial leads
        val leadH = h * 0.14f
        val leadBrush = Brush.verticalGradient(
            colors = listOf(Color(0xFF78909C), Color(0xFFECEFF1), Color(0xFF455A64)),
            startY = cy - leadH / 2f,
            endY = cy + leadH / 2f
        )
        drawRoundRect(
            brush = leadBrush,
            topLeft = Offset(0f, cy - leadH / 2f),
            size = Size(w, leadH),
            cornerRadius = CornerRadius(4f, 4f)
        )

        // 2. Dumbbell ceramic resistor body (left cap, center waist, right cap)
        val bodyLeft = w * 0.15f
        val bodyRight = w * 0.85f
        val bodyW = bodyRight - bodyLeft
        val capW = bodyW * 0.22f
        val capH = h * 0.74f
        val waistH = h * 0.60f

        val bodyBrush = Brush.verticalGradient(
            colors = listOf(bodyTop, bodyMid, bodyBot),
            startY = cy - capH / 2f,
            endY = cy + capH / 2f
        )

        // Center waist
        drawRoundRect(
            brush = bodyBrush,
            topLeft = Offset(bodyLeft + capW * 0.5f, cy - waistH / 2f),
            size = Size(bodyW - capW, waistH),
            cornerRadius = CornerRadius(14f, 14f)
        )
        // Left ceramic bulb
        drawRoundRect(
            brush = bodyBrush,
            topLeft = Offset(bodyLeft, cy - capH / 2f),
            size = Size(capW, capH),
            cornerRadius = CornerRadius(24f, 24f)
        )
        // Right ceramic bulb
        drawRoundRect(
            brush = bodyBrush,
            topLeft = Offset(bodyRight - capW, cy - capH / 2f),
            size = Size(capW, capH),
            cornerRadius = CornerRadius(24f, 24f)
        )

        // 3. Glossy wrapped color bands
        val bandW = w * 0.055f
        bands.forEachIndexed { idx, colorIdx ->
            val bx = w * bandFractions[idx] - bandW / 2f
            val isOnCap = idx == 0 || idx == bands.lastIndex
            val bh = if (isOnCap) capH * 0.96f else waistH
            val topY = cy - bh / 2f
            val baseColor = resistorColors[colorIdx].color

            val bandBrush = Brush.verticalGradient(
                colors = listOf(
                    baseColor.copy(alpha = 0.95f),
                    baseColor,
                    Color.Black.copy(alpha = 0.35f)
                ),
                startY = topY,
                endY = topY + bh
            )
            drawRoundRect(
                brush = bandBrush,
                topLeft = Offset(bx, topY),
                size = Size(bandW, bh),
                cornerRadius = CornerRadius(3f, 3f)
            )
            // Specular highlight strip on band
            drawRect(
                color = Color.White.copy(alpha = 0.22f),
                topLeft = Offset(bx, topY + bh * 0.14f),
                size = Size(bandW, bh * 0.12f)
            )
            // Active band selection highlight
            if (activeBand == idx) {
                drawRoundRect(
                    color = MechaCyan,
                    topLeft = Offset(bx - 3f, topY - 4f),
                    size = Size(bandW + 6f, bh + 8f),
                    cornerRadius = CornerRadius(5f, 5f),
                    style = Stroke(width = 3f)
                )
            }
        }
    }
}

@Composable
fun ResistorCalcScreen(onBack: () -> Unit) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Manual/SMD, 1 = Camera AR Scanner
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
    val currentBands = if (isFiveBand) listOf(b1, b2, b3, multIdx, tolIdx) else listOf(b1, b2, multIdx, tolIdx)

    Scaffold(
        containerColor = MechaBg,
        topBar = {
            MechaTopBar(
                title = "Resistor & AR Scanner",
                subtitle = "3D COLOR CODE • CAMERA AR • SMD",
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
            TabRow(selectedTabIndex = selectedTab, containerColor = MechaSurface) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Manual & SMD") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Camera AR") })
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !isFiveBand, onClick = { isFiveBand = false; activeBand = 0 }, label = { Text("4-Band Carbon") })
                FilterChip(selected = isFiveBand, onClick = { isFiveBand = true; activeBand = 0 }, label = { Text("5-Band Metal") })
            }

            if (selectedTab == 1) {
                ResistorCameraScannerPanel(
                    isFiveBand = isFiveBand,
                    onApplyDetected = { detected ->
                        if (isFiveBand && detected.size >= 5) {
                            b1 = detected[0]; b2 = detected[1]; b3 = detected[2]; multIdx = detected[3]; tolIdx = detected[4]
                        } else if (!isFiveBand && detected.size >= 4) {
                            b1 = detected[0]; b2 = detected[1]; multIdx = detected[2]; tolIdx = detected[3]
                        }
                        selectedTab = 0
                    }
                )
            } else {
                ReadoutTile(
                    label = "Decoded Resistance",
                    value = formatOhms(ohms),
                    unit = tolText,
                    accent = MechaAmber,
                    modifier = Modifier.fillMaxWidth()
                )

                // Realistic 3D axial resistor body
                MechaCard {
                    Text("TAP ANY COLOR BAND ON THE RESISTOR", style = MaterialTheme.typography.labelSmall, color = MechaCyan)
                    Spacer(Modifier.height(6.dp))
                    RealisticResistorCanvas(
                        bands = currentBands,
                        isFiveBand = isFiveBand,
                        activeBand = activeBand,
                        onSelectBand = { activeBand = it }
                    )
                    Spacer(Modifier.height(10.dp))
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
}
