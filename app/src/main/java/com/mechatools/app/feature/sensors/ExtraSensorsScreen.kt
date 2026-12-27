package com.mechatools.app.feature.sensors

import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.BatteryManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.mechatools.app.ui.components.MechaCard
import com.mechatools.app.ui.components.MechaTopBar
import com.mechatools.app.ui.components.ReadoutTile
import com.mechatools.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale
import kotlin.math.pow

@Composable
fun ExtraSensorsScreen(onBack: () -> Unit) {
    val context = LocalContext.current

    // Gyroscope
    var gyro by remember { mutableStateOf(Vec3Sample(0f, 0f, 0f, 0L)) }
    LaunchedEffect(Unit) {
        SensorFlowProvider.vec3Flow(context, Sensor.TYPE_GYROSCOPE, SensorManager.SENSOR_DELAY_UI).collect {
            gyro = it
        }
    }

    // Barometer
    var pressureHpa by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        SensorFlowProvider.scalarFlow(context, Sensor.TYPE_PRESSURE).collect {
            pressureHpa = it
        }
    }
    val altitudeM = if (pressureHpa > 0f) {
        44330.0 * (1.0 - (pressureHpa / 1013.25).pow(0.1903))
    } else 0.0
    val pressurePsi = pressureHpa * 0.0145038

    // Proximity IR Parts Counter
    var proxCm by remember { mutableFloatStateOf(5f) }
    var partsCount by remember { mutableIntStateOf(0) }
    var wasNear by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        SensorFlowProvider.scalarFlow(context, Sensor.TYPE_PROXIMITY).collect { v ->
            proxCm = v
            val isNear = v < 2.0f
            if (isNear && !wasNear) {
                partsCount++
            }
            wasNear = isNear
        }
    }

    // Battery / USB Power Diagnostics
    var voltageMv by remember { mutableIntStateOf(0) }
    var currentMa by remember { mutableIntStateOf(0) }
    var tempC by remember { mutableFloatStateOf(0f) }
    var levelPct by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        val bm = context.getSystemService(android.content.Context.BATTERY_SERVICE) as BatteryManager
        while (isActive) {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (intent != null) {
                voltageMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
                tempC = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f
                levelPct = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, 0)
            }
            currentMa = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) / 1000
            delay(1000)
        }
    }
    val powerW = (voltageMv / 1000.0) * (currentMa / 1000.0)

    Scaffold(
        containerColor = MechaBg,
        topBar = {
            MechaTopBar(
                title = "All-in-One Sensor Suite",
                subtitle = "GYRO • BAROMETER • IR COUNTER • POWER",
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
            // 1. Proximity IR Parts Counter
            MechaCard(borderColor = if (wasNear) MechaEmerald else MechaBorder) {
                Text("IR PROXIMITY PARTS / STROKE COUNTER", style = MaterialTheme.typography.labelMedium, color = MechaEmerald)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ReadoutTile("Count", partsCount.toString(), "pcs", MechaEmerald, Modifier.weight(1f))
                    ReadoutTile("Sensor", if (wasNear) "TRIGGERED" else "CLEAR", "${proxCm.toInt()}cm", MechaCyan, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { partsCount = 0 }, modifier = Modifier.fillMaxWidth()) {
                    Text("RESET COUNTER")
                }
            }

            // 2. Gyroscope (Angular Velocity)
            MechaCard {
                Text("GYROSCOPE (ANGULAR VELOCITY)", style = MaterialTheme.typography.labelMedium, color = MechaCyan)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReadoutTile("ωx", String.format(Locale.US, "%+.1f", Math.toDegrees(gyro.x.toDouble())), "°/s", MechaCyan, Modifier.weight(1f))
                    ReadoutTile("ωy", String.format(Locale.US, "%+.1f", Math.toDegrees(gyro.y.toDouble())), "°/s", MechaEmerald, Modifier.weight(1f))
                    ReadoutTile("ωz", String.format(Locale.US, "%+.1f", Math.toDegrees(gyro.z.toDouble())), "°/s", MechaAmber, Modifier.weight(1f))
                }
            }

            // 3. Barometer / Pressure & Altitude
            MechaCard {
                Text("BAROMETER & ALTIMETER", style = MaterialTheme.typography.labelMedium, color = MechaPurple)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReadoutTile("Pressure", String.format(Locale.US, "%.1f", pressureHpa), "hPa", MechaPurple, Modifier.weight(1f))
                    ReadoutTile("PSI", String.format(Locale.US, "%.2f", pressurePsi), "psi", MechaCyan, Modifier.weight(1f))
                    ReadoutTile("Alt", String.format(Locale.US, "%.0f", altitudeM), "m", MechaAmber, Modifier.weight(1f))
                }
            }

            // 4. Battery & USB Charger Diagnostics
            MechaCard {
                Text("USB / BATTERY POWER DIAGNOSTICS ($levelPct%)", style = MaterialTheme.typography.labelMedium, color = MechaAmber)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReadoutTile("Voltage", String.format(Locale.US, "%.2f", voltageMv / 1000f), "V", MechaAmber, Modifier.weight(1f))
                    ReadoutTile("Current", "$currentMa", "mA", MechaCyan, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReadoutTile("Power", String.format(Locale.US, "%.2f", powerW), "W", MechaEmerald, Modifier.weight(1f))
                    ReadoutTile("Temp", String.format(Locale.US, "%.1f", tempC), "°C", if (tempC > 40f) MechaRed else MechaTextPrimary, Modifier.weight(1f))
                }
            }
        }
    }
}
