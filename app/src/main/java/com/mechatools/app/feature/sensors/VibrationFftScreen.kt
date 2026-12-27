package com.mechatools.app.feature.sensors

import android.hardware.Sensor
import android.hardware.SensorManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
fun VibrationFftScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var isRunning by remember { mutableStateOf(true) }
    var selectedAxis by remember { mutableStateOf("MAG") } // MAG, X, Y, Z

    var waveform by remember { mutableStateOf(List(128) { 0f }) }
    var fftResult by remember { mutableStateOf(FftResult(0.0, 0.0, 0.0, 0.0, emptyList())) }
    var peakHoldG by remember { mutableDoubleStateOf(0.0) }

    LaunchedEffect(isRunning, selectedAxis) {
        if (!isRunning) return@LaunchedEffect
        val fftWindow = FloatArray(256)
        var idx = 0
        var lastTs = 0L
        var avgDtNs = 10_000_000.0 // ~100 Hz initial estimate

        SensorFlowProvider.vec3Flow(
            context = context,
            sensorType = Sensor.TYPE_ACCELEROMETER,
            samplingPeriodUs = SensorManager.SENSOR_DELAY_FASTEST
        ).collect { sample ->
            if (lastTs != 0L) {
                val dt = (sample.timestampNs - lastTs).toDouble()
                if (dt > 500_000.0 && dt < 200_000_000.0) {
                    avgDtNs = avgDtNs * 0.92 + dt * 0.08
                }
            }
            lastTs = sample.timestampNs

            val v = when (selectedAxis) {
                "X" -> sample.x
                "Y" -> sample.y
                "Z" -> sample.z
                else -> sample.magnitude
            }
            fftWindow[idx] = v
            idx++

            if (idx >= fftWindow.size) {
                val fs = 1_000_000_000.0 / avgDtNs
                val res = FftAnalyzer.analyze(fftWindow, fs)
                fftResult = res
                if (res.peakG > peakHoldG) peakHoldG = res.peakG
                waveform = fftWindow.takeLast(128)
                // 50% overlap shift for responsive updates
                System.arraycopy(fftWindow, 128, fftWindow, 0, 128)
                idx = 128
            }
        }
    }

    Scaffold(
        containerColor = MechaBg,
        topBar = {
            MechaTopBar(
                title = "Vibration & FFT Analyzer",
                subtitle = String.format(Locale.US, "Fs: %.0f Hz • 256-pt Radix-2 FFT", fftResult.sampleRateHz),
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
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ReadoutTile(
                    label = "Dominant Freq",
                    value = String.format(Locale.US, "%.1f", fftResult.dominantHz),
                    unit = "Hz",
                    accent = MechaCyan,
                    modifier = Modifier.weight(1f)
                )
                ReadoutTile(
                    label = "Estimated RPM",
                    value = String.format(Locale.US, "%.0f", fftResult.rpm),
                    unit = "RPM",
                    accent = MechaAmber,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ReadoutTile(
                    label = "Live Peak G",
                    value = String.format(Locale.US, "%.3f", fftResult.peakG),
                    unit = "g",
                    accent = MechaEmerald,
                    modifier = Modifier.weight(1f)
                )
                ReadoutTile(
                    label = "Max Peak Hold",
                    value = String.format(Locale.US, "%.3f", peakHoldG),
                    unit = "g",
                    accent = MechaRed,
                    modifier = Modifier.weight(1f)
                )
            }

            // Axis selector + controls
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("MAG", "X", "Y", "Z").forEach { axis ->
                    FilterChip(
                        selected = selectedAxis == axis,
                        onClick = { selectedAxis = axis },
                        label = { Text(axis) }
                    )
                }
                Spacer(Modifier.weight(1f))
                OutlinedButton(onClick = { peakHoldG = 0.0 }) {
                    Text("Reset Peak")
                }
            }

            MechaCard {
                Text("TIME-DOMAIN WAVEFORM (m/s²)", style = MaterialTheme.typography.labelMedium, color = MechaCyan)
                Spacer(Modifier.height(8.dp))
                LiveWaveformCanvas(
                    samples = waveform,
                    lineColor = MechaCyan
                )
            }

            MechaCard {
                Text("FFT FREQUENCY SPECTRUM", style = MaterialTheme.typography.labelMedium, color = MechaAmber)
                Spacer(Modifier.height(8.dp))
                LiveWaveformCanvas(
                    samples = fftResult.spectrum.drop(2),
                    lineColor = MechaAmber,
                    minVal = 0f,
                    isBarSpectrum = true
                )
            }

            Button(
                onClick = { isRunning = !isRunning },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRunning) MechaRed else MechaEmerald
                )
            ) {
                Text(if (isRunning) "PAUSE ACQUISITION" else "RESUME ACQUISITION")
            }
        }
    }
}
