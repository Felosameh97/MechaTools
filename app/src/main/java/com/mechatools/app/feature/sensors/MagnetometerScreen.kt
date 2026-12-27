package com.mechatools.app.feature.sensors

import android.hardware.Sensor
import android.hardware.SensorManager
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.mechatools.app.ui.components.LiveWaveformCanvas
import com.mechatools.app.ui.components.MechaCard
import com.mechatools.app.ui.components.MechaTopBar
import com.mechatools.app.ui.components.ReadoutTile
import com.mechatools.app.ui.theme.*
import java.util.Locale

@Composable
fun MagnetometerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var sample by remember { mutableStateOf(Vec3Sample(0f, 0f, 0f, 0L)) }
    var peakUt by remember { mutableFloatStateOf(0f) }
    var history by remember { mutableStateOf(List(80) { 45f }) }

    LaunchedEffect(Unit) {
        SensorFlowProvider.vec3Flow(
            context = context,
            sensorType = Sensor.TYPE_MAGNETIC_FIELD,
            samplingPeriodUs = SensorManager.SENSOR_DELAY_UI
        ).collect { s ->
            sample = s
            val mag = s.magnitude
            if (mag > peakUt) peakUt = mag
            history = (history + mag).takeLast(80)
        }
    }

    val total = sample.magnitude
    val statusColor = when {
        total > 120f -> MechaRed
        total > 75f -> MechaAmber
        else -> MechaPurple
    }

    Scaffold(
        containerColor = MechaBg,
        topBar = {
            MechaTopBar(
                title = "Magnetometer / EMF",
                subtitle = "3-AXIS MAGNETIC FLUX (µT)",
                onBack = onBack
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ReadoutTile(
                    label = "Total Flux |B|",
                    value = String.format(Locale.US, "%.1f", total),
                    unit = "µT",
                    accent = statusColor,
                    modifier = Modifier.weight(1f)
                )
                ReadoutTile(
                    label = "Peak Hold",
                    value = String.format(Locale.US, "%.1f", peakUt),
                    unit = "µT",
                    accent = MechaAmber,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReadoutTile(
                    label = "Bx",
                    value = String.format(Locale.US, "%+.1f", sample.x),
                    unit = "µT",
                    accent = MechaCyan,
                    modifier = Modifier.weight(1f)
                )
                ReadoutTile(
                    label = "By",
                    value = String.format(Locale.US, "%+.1f", sample.y),
                    unit = "µT",
                    accent = MechaEmerald,
                    modifier = Modifier.weight(1f)
                )
                ReadoutTile(
                    label = "Bz",
                    value = String.format(Locale.US, "%+.1f", sample.z),
                    unit = "µT",
                    accent = MechaPurple,
                    modifier = Modifier.weight(1f)
                )
            }

            MechaCard(borderColor = statusColor) {
                Text(
                    text = when {
                        total > 120f -> "STRONG EMF / SOLENOID / MOTOR DETECTED"
                        total > 75f -> "ELEVATED MAGNETIC FIELD"
                        else -> "NORMAL EARTH BACKGROUND (~25–65 µT)"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = statusColor
                )
                Spacer(Modifier.height(8.dp))
                LiveWaveformCanvas(
                    samples = history,
                    lineColor = statusColor,
                    minVal = 0f
                )
            }

            OutlinedButton(
                onClick = { peakUt = 0f },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("RESET PEAK")
            }
        }
    }
}
