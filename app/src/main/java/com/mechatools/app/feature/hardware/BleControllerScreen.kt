package com.mechatools.app.feature.hardware

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mechatools.app.ui.components.MechaCard
import com.mechatools.app.ui.components.MechaTopBar
import com.mechatools.app.ui.theme.*

@Composable
fun BleControllerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val manager = remember { BleControllerManager(context) }

    val isScanning by manager.isScanning.collectAsState()
    val scanned by manager.scannedDevices.collectAsState()
    val connected by manager.connectedNodes.collectAsState()
    val logs by manager.telemetryLog.collectAsState()

    var relays by remember { mutableStateOf(List(4) { false }) }
    var pwmValue by remember { mutableFloatStateOf(0f) }

    val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.all { it }) manager.startScan()
    }

    DisposableEffect(Unit) {
        onDispose { manager.disconnectAll() }
    }

    Scaffold(
        containerColor = MechaBg,
        topBar = {
            MechaTopBar(
                title = "BLE Controller",
                subtitle = "ESP32 NimBLE • ${connected.size} CONNECTED",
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
            // Emergency Stop Button
            Button(
                onClick = {
                    relays = List(4) { false }
                    pwmValue = 0f
                    manager.sendCommandToAll("ESTOP")
                },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MechaRed)
            ) {
                Text("⚠ EMERGENCY STOP (ALL OFF)", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            }

            // Scan Controls
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (isScanning) manager.stopScan() else permLauncher.launch(perms)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (isScanning) "STOP SCAN" else "SCAN ESP32 BLE")
                }
                OutlinedButton(
                    onClick = { manager.disconnectAll() },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("DISCONNECT ALL")
                }
            }

            if (scanned.isNotEmpty()) {
                MechaCard {
                    Text("DISCOVERED DEVICES (TAP TO CONNECT)", style = MaterialTheme.typography.labelMedium, color = MechaCyan)
                    Spacer(Modifier.height(6.dp))
                    scanned.take(6).forEach { dev ->
                        val isConn = connected.containsKey(dev.address)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(dev.name, style = MaterialTheme.typography.titleMedium)
                                Text("${dev.address} • ${dev.rssi} dBm", style = MaterialTheme.typography.labelSmall)
                            }
                            Button(
                                onClick = { manager.connect(dev) },
                                enabled = !isConn
                            ) {
                                Text(if (isConn) "LINKED" else "CONNECT")
                            }
                        }
                    }
                }
            }

            // 4-Channel Relay Bank
            MechaCard {
                Text("RELAY CHANNELS (R1–R4)", style = MaterialTheme.typography.labelMedium, color = MechaAmber)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    relays.forEachIndexed { idx, isOn ->
                        Button(
                            onClick = {
                                val next = !isOn
                                relays = relays.toMutableList().apply { this[idx] = next }
                                manager.sendCommandToAll("R${idx + 1}:${if (next) 1 else 0}")
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isOn) MechaEmerald else MechaSurfaceElevated
                            )
                        ) {
                            Text("R${idx + 1}", color = if (isOn) MechaBg else MechaTextPrimary)
                        }
                    }
                }
            }

            // PWM Slider
            MechaCard {
                val pwmInt = pwmValue.toInt()
                val pct = (pwmInt * 100) / 255
                Text("PWM OUTPUT: $pwmInt / 255 ($pct%)", style = MaterialTheme.typography.labelMedium, color = MechaCyan)
                Slider(
                    value = pwmValue,
                    onValueChange = { pwmValue = it },
                    onValueChangeFinished = { manager.sendCommandToAll("PWM:${pwmValue.toInt()}") },
                    valueRange = 0f..255f
                )
            }

            // Live Telemetry Console
            MechaCard {
                Text("LIVE TELEMETRY CONSOLE", style = MaterialTheme.typography.labelMedium, color = MechaEmerald)
                Spacer(Modifier.height(6.dp))
                logs.takeLast(12).forEach { line ->
                    Text(
                        text = line,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = MechaTextSecondary
                    )
                }
            }
        }
    }
}
