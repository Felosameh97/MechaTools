package com.mechatools.app.feature.sensors

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mechatools.app.ui.components.MechaTopBar
import com.mechatools.app.ui.components.ToolMenuCard
import com.mechatools.app.ui.theme.*

@Composable
fun SensorsHubScreen(
    onOpenGlobalAr: () -> Unit,
    onOpenVibration: () -> Unit,
    onOpenInclinometer: () -> Unit,
    onOpenLight: () -> Unit,
    onOpenSound: () -> Unit,
    onOpenMagnetometer: () -> Unit,
    onOpenCamera: () -> Unit,
    onOpenExtraSensors: () -> Unit
) {
    Scaffold(
        containerColor = MechaBg,
        topBar = {
            MechaTopBar(
                title = "Live Hardware Sensors",
                subtitle = "REAL-TIME INSTRUMENTATION"
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            item {
                ToolMenuCard(
                    title = "Global AR Workbench & Counter",
                    subtitle = "Live AR labels, Search & Beep target lock (Resistors/Caps/ICs/LEDs) + Parts Counter",
                    icon = Icons.Default.CenterFocusStrong,
                    accent = MechaEmerald,
                    badge = "AR",
                    onClick = onOpenGlobalAr
                )
            }
            item {
                ToolMenuCard(
                    title = "Vibration & FFT RPM Analyzer",
                    subtitle = "High-rate accelerometer, live waveform, FFT dominant Hz, RPM & Peak G",
                    icon = Icons.Default.GraphicEq,
                    accent = MechaCyan,
                    badge = "FFT",
                    onClick = onOpenVibration
                )
            }
            item {
                ToolMenuCard(
                    title = "Camera Stroboscope & PCB Magnifier",
                    subtitle = "Flash RPM stroboscope tachometer + zoomed SMD/PCB inspection camera",
                    icon = Icons.Default.CameraAlt,
                    accent = MechaAmber,
                    badge = "CAM",
                    onClick = onOpenCamera
                )
            }
            item {
                ToolMenuCard(
                    title = "Digital Inclinometer / Spirit Level",
                    subtitle = "Live Pitch & Roll angle readout with relative Zero calibration",
                    icon = Icons.Default.Straighten,
                    accent = MechaEmerald,
                    badge = "DEG",
                    onClick = onOpenInclinometer
                )
            }
            item {
                ToolMenuCard(
                    title = "Light Meter (Lux)",
                    subtitle = "Ambient illuminance monitor with live Min / Max / Avg statistics",
                    icon = Icons.Default.LightMode,
                    accent = MechaAmber,
                    badge = "LUX",
                    onClick = onOpenLight
                )
            }
            item {
                ToolMenuCard(
                    title = "Sound / Decibel Meter (dB)",
                    subtitle = "Acoustic noise level monitor for motors, bearings, and machines",
                    icon = Icons.Default.VolumeUp,
                    accent = MechaRed,
                    badge = "dB SPL",
                    onClick = onOpenSound
                )
            }
            item {
                ToolMenuCard(
                    title = "Magnetometer / EMF Detector",
                    subtitle = "3-axis magnetic flux (µT) for motors, solenoids, and live wires",
                    icon = Icons.Default.Explore,
                    accent = MechaPurple,
                    badge = "µT",
                    onClick = onOpenMagnetometer
                )
            }
            item {
                ToolMenuCard(
                    title = "All-in-One Sensor Suite",
                    subtitle = "IR Proximity Parts Counter, Gyroscope (°/s), Barometer & USB Power",
                    icon = Icons.Default.Sensors,
                    accent = MechaCyan,
                    badge = "ALL",
                    onClick = onOpenExtraSensors
                )
            }
        }
    }
}
