package com.mechatools.app.feature.hardware

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mechatools.app.ui.components.MechaTopBar
import com.mechatools.app.ui.components.ToolMenuCard
import com.mechatools.app.ui.theme.*

@Composable
fun HardwareHubScreen(
    onOpenBle: () -> Unit,
    onOpenWifiMqtt: () -> Unit,
    onOpenUsbSerial: () -> Unit
) {
    Scaffold(
        containerColor = MechaBg,
        topBar = {
            MechaTopBar(
                title = "Hardware & Telemetry",
                subtitle = "ESP32 • ARDUINO • STM32 • PLC"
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
                    title = "BLE Controller & Telemetry",
                    subtitle = "NimBLE Multi-Client scan & connect, 4 Relays, PWM slider, E-STOP & telemetry",
                    icon = Icons.Default.Bluetooth,
                    accent = MechaCyan,
                    badge = "NimBLE",
                    onClick = onOpenBle
                )
            }
            item {
                ToolMenuCard(
                    title = "Wi-Fi / HTTP / MQTT Controller",
                    subtitle = "Send REST GET/POST commands to ESP32 or pub/sub via MQTT 3.1.1 broker",
                    icon = Icons.Default.Wifi,
                    accent = MechaEmerald,
                    badge = "TCP/IP",
                    onClick = onOpenWifiMqtt
                )
            }
            item {
                ToolMenuCard(
                    title = "USB-OTG Serial Monitor & Plotter",
                    subtitle = "Direct OTG cable link to ESP32/Arduino with terminal & live waveform plotter",
                    icon = Icons.Default.Usb,
                    accent = MechaAmber,
                    badge = "OTG",
                    onClick = onOpenUsbSerial
                )
            }
        }
    }
}
