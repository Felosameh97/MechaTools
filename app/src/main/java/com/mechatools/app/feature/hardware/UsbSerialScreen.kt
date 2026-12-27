package com.mechatools.app.feature.hardware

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
import com.mechatools.app.ui.components.LiveWaveformCanvas
import com.mechatools.app.ui.components.MechaCard
import com.mechatools.app.ui.components.MechaTopBar
import com.mechatools.app.ui.theme.*

@Composable
fun UsbSerialScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager = remember { UsbSerialManager(context) }

    val isConnected by manager.isConnected.collectAsState()
    val logs by manager.logs.collectAsState()
    val plotSamples by manager.plotSamples.collectAsState()

    var baudRate by remember { mutableIntStateOf(115200) }
    var txInput by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        onDispose { manager.disconnect() }
    }

    Scaffold(
        containerColor = MechaBg,
        topBar = {
            MechaTopBar(
                title = "USB-OTG Serial",
                subtitle = if (isConnected) "CONNECTED @ $baudRate BAUD" else "MONITOR & LIVE PLOTTER",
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(9600, 57600, 115200).forEach { b ->
                    FilterChip(
                        selected = baudRate == b,
                        onClick = { baudRate = b },
                        label = { Text("$b") }
                    )
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = {
                        if (isConnected) manager.disconnect()
                        else manager.connectFirstAvailable(baudRate, scope)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isConnected) MechaRed else MechaEmerald
                    )
                ) {
                    Text(if (isConnected) "CLOSE" else "CONNECT", color = MechaBg)
                }
            }

            MechaCard {
                Text("SERIAL PLOTTER (AUTO-PARSES NUMERIC RX)", style = MaterialTheme.typography.labelMedium, color = MechaAmber)
                Spacer(Modifier.height(8.dp))
                LiveWaveformCanvas(
                    samples = plotSamples,
                    lineColor = MechaAmber
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = txInput,
                    onValueChange = { txInput = it },
                    label = { Text("Send Serial Command") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (txInput.isNotBlank()) {
                            manager.send(txInput)
                            txInput = ""
                        }
                    },
                    modifier = Modifier.padding(top = 8.dp)
                ) { Text("TX") }
            }

            MechaCard {
                Text("SERIAL MONITOR TERMINAL", style = MaterialTheme.typography.labelMedium, color = MechaCyan)
                Spacer(Modifier.height(6.dp))
                logs.takeLast(14).forEach { line ->
                    Text(line, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = MechaTextSecondary)
                }
            }
        }
    }
}
