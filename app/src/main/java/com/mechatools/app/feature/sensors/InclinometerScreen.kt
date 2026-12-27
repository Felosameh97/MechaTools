package com.mechatools.app.feature.sensors

import android.hardware.Sensor
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.mechatools.app.ui.components.MechaCard
import com.mechatools.app.ui.components.MechaTopBar
import com.mechatools.app.ui.components.ReadoutTile
import com.mechatools.app.ui.theme.*
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

@Composable
fun InclinometerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var rawPitch by remember { mutableFloatStateOf(0f) }
    var rawRoll by remember { mutableFloatStateOf(0f) }
    var zeroPitch by remember { mutableFloatStateOf(0f) }
    var zeroRoll by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        SensorFlowProvider.vec3Flow(
            context = context,
            sensorType = Sensor.TYPE_ACCELEROMETER,
            samplingPeriodUs = SensorManager.SENSOR_DELAY_GAME
        ).collect { s ->
            val pitch = Math.toDegrees(
                atan2(-s.y.toDouble(), sqrt((s.x * s.x + s.z * s.z).toDouble()))
            ).toFloat()
            val roll = Math.toDegrees(
                atan2(s.x.toDouble(), s.z.toDouble())
            ).toFloat()
            // Low-pass smoothing
            rawPitch = rawPitch * 0.85f + pitch * 0.15f
            rawRoll = rawRoll * 0.85f + roll * 0.15f
        }
    }

    val relPitch = rawPitch - zeroPitch
    val relRoll = rawRoll - zeroRoll
    val isLevel = abs(relPitch) < 0.8f && abs(relRoll) < 0.8f

    Scaffold(
        containerColor = MechaBg,
        topBar = {
            MechaTopBar(
                title = "Digital Inclinometer",
                subtitle = "SPIRIT LEVEL • PITCH & ROLL",
                onBack = onBack
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ReadoutTile(
                    label = "Pitch (Y)",
                    value = String.format(Locale.US, "%+.1f", relPitch),
                    unit = "°",
                    accent = if (abs(relPitch) < 0.8f) MechaEmerald else MechaCyan,
                    modifier = Modifier.weight(1f)
                )
                ReadoutTile(
                    label = "Roll (X)",
                    value = String.format(Locale.US, "%+.1f", relRoll),
                    unit = "°",
                    accent = if (abs(relRoll) < 0.8f) MechaEmerald else MechaAmber,
                    modifier = Modifier.weight(1f)
                )
            }

            MechaCard(
                modifier = Modifier.weight(1f),
                borderColor = if (isLevel) MechaEmerald else MechaBorder
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(250.dp)) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val radius = size.minDimension / 2f - 12f

                        // Outer ring & reticle
                        drawCircle(MechaBorder, radius, Offset(cx, cy), style = Stroke(3f))
                        drawCircle(MechaBorder, radius * 0.6f, Offset(cx, cy), style = Stroke(1.5f))
                        drawCircle(
                            if (isLevel) MechaEmerald else MechaCyan,
                            radius * 0.22f,
                            Offset(cx, cy),
                            style = Stroke(2f)
                        )
                        drawLine(MechaBorder, Offset(cx - radius, cy), Offset(cx + radius, cy), 1.5f)
                        drawLine(MechaBorder, Offset(cx, cy - radius), Offset(cx, cy + radius), 1.5f)

                        // Bubble position clamped to circle
                        val maxDeg = 45f
                        val bx = cx + (relRoll / maxDeg).coerceIn(-1f, 1f) * (radius - 22f)
                        val by = cy + (relPitch / maxDeg).coerceIn(-1f, 1f) * (radius - 22f)

                        drawCircle(
                            color = (if (isLevel) MechaEmerald else MechaCyan).copy(alpha = 0.25f),
                            radius = 26f,
                            center = Offset(bx, by)
                        )
                        drawCircle(
                            color = if (isLevel) MechaEmerald else MechaCyan,
                            radius = 16f,
                            center = Offset(bx, by)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        zeroPitch = rawPitch
                        zeroRoll = rawRoll
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("SET ZERO (RELATIVE)")
                }
                OutlinedButton(
                    onClick = {
                        zeroPitch = 0f
                        zeroRoll = 0f
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("CLEAR ZERO")
                }
            }
        }
    }
}
