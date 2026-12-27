package com.mechatools.app.feature.sensors

import android.hardware.Sensor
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
fun LightMeterScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var lux by remember { mutableFloatStateOf(0f) }
    var minLux by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    var maxLux by remember { mutableFloatStateOf(0f) }
    var sumLux by remember { mutableDoubleStateOf(0.0) }
    var count by remember { mutableIntStateOf(0) }
    var history by remember { mutableStateOf(List(60) { 0f }) }

    LaunchedEffect(Unit) {
        SensorFlowProvider.scalarFlow(context, Sensor.TYPE_LIGHT).collect { v ->
            lux = v
            if (v < minLux) minLux = v
            if (v > maxLux) maxLux = v
            sumLux += v
            count++
            history = (history + v).takeLast(60)
        }
    }

    val avgLux = if (count > 0) (sumLux / count).toFloat() else 0f

    Scaffold(
        containerColor = MechaBg,
        topBar = {
            MechaTopBar(
                title = "Light Meter (Lux)",
                subtitle = "AMBIENT ILLUMINANCE MONITOR",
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
            ReadoutTile(
                label = "Live Illuminance",
                value = String.format(Locale.US, "%.1f", lux),
                unit = "lx",
                accent = MechaAmber,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReadoutTile(
                    label = "Min",
                    value = if (count > 0) String.format(Locale.US, "%.0f", minLux) else "--",
                    unit = "lx",
                    accent = MechaCyan,
                    modifier = Modifier.weight(1f)
                )
                ReadoutTile(
                    label = "Avg",
                    value = String.format(Locale.US, "%.0f", avgLux),
                    unit = "lx",
                    accent = MechaEmerald,
                    modifier = Modifier.weight(1f)
                )
                ReadoutTile(
                    label = "Max",
                    value = String.format(Locale.US, "%.0f", maxLux),
                    unit = "lx",
                    accent = MechaRed,
                    modifier = Modifier.weight(1f)
                )
            }

            MechaCard {
                Text("LUX TREND", style = MaterialTheme.typography.labelMedium, color = MechaAmber)
                Spacer(Modifier.height(8.dp))
                LiveWaveformCanvas(
                    samples = history,
                    lineColor = MechaAmber,
                    minVal = 0f
                )
            }

            OutlinedButton(
                onClick = {
                    minLux = Float.MAX_VALUE
                    maxLux = 0f
                    sumLux = 0.0
                    count = 0
                    history = List(60) { 0f }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("RESET STATISTICS")
            }
        }
    }
}
