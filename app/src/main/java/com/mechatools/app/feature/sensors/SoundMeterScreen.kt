package com.mechatools.app.feature.sensors

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.mechatools.app.ui.components.LiveWaveformCanvas
import com.mechatools.app.ui.components.MechaCard
import com.mechatools.app.ui.components.MechaTopBar
import com.mechatools.app.ui.components.ReadoutTile
import com.mechatools.app.ui.theme.*
import java.util.Locale

@Composable
fun SoundMeterScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    var currentDb by remember { mutableFloatStateOf(0f) }
    var peakDb by remember { mutableFloatStateOf(0f) }
    var sumDb by remember { mutableDoubleStateOf(0.0) }
    var count by remember { mutableIntStateOf(0) }
    var history by remember { mutableStateOf(List(80) { 30f }) }

    LaunchedEffect(hasPermission) {
        if (!hasPermission) return@LaunchedEffect
        AudioDecibelEngine.soundFlow().collect { sample ->
            currentDb = sample.dbSpl
            if (sample.dbSpl > peakDb) peakDb = sample.dbSpl
            sumDb += sample.dbSpl
            count++
            history = (history + sample.dbSpl).takeLast(80)
        }
    }

    val avgDb = if (count > 0) (sumDb / count).toFloat() else 0f
    val levelColor = when {
        currentDb >= 85f -> MechaRed
        currentDb >= 70f -> MechaAmber
        else -> MechaEmerald
    }

    Scaffold(
        containerColor = MechaBg,
        topBar = {
            MechaTopBar(
                title = "Sound / Decibel Meter",
                subtitle = "MACHINE ACOUSTIC MONITOR (dB SPL)",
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
            if (!hasPermission) {
                MechaCard(borderColor = MechaAmber) {
                    Text("Microphone Permission Required", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Grant RECORD_AUDIO to measure live machine & motor decibel levels.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = { launcher.launch(Manifest.permission.RECORD_AUDIO) }) {
                        Text("GRANT MICROPHONE ACCESS")
                    }
                }
            } else {
                ReadoutTile(
                    label = "Live Sound Level",
                    value = String.format(Locale.US, "%.1f", currentDb),
                    unit = "dB",
                    accent = levelColor,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ReadoutTile(
                        label = "Average",
                        value = String.format(Locale.US, "%.1f", avgDb),
                        unit = "dB",
                        accent = MechaCyan,
                        modifier = Modifier.weight(1f)
                    )
                    ReadoutTile(
                        label = "Peak Hold",
                        value = String.format(Locale.US, "%.1f", peakDb),
                        unit = "dB",
                        accent = MechaRed,
                        modifier = Modifier.weight(1f)
                    )
                }

                MechaCard {
                    Text("ACOUSTIC LEVEL HISTORY (20–120 dB)", style = MaterialTheme.typography.labelMedium, color = levelColor)
                    Spacer(Modifier.height(8.dp))
                    LiveWaveformCanvas(
                        samples = history,
                        lineColor = levelColor,
                        minVal = 20f,
                        maxVal = 115f
                    )
                }

                OutlinedButton(
                    onClick = {
                        peakDb = 0f
                        sumDb = 0.0
                        count = 0
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("RESET PEAK & AVG")
                }
            }
        }
    }
}
