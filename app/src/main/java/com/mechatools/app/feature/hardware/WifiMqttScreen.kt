package com.mechatools.app.feature.hardware

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mechatools.app.ui.components.MechaCard
import com.mechatools.app.ui.components.MechaTopBar
import com.mechatools.app.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun WifiMqttScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = HTTP, 1 = MQTT
    var logs by remember { mutableStateOf(listOf("[NET] Ready for ESP32 HTTP / MQTT")) }

    // HTTP state
    var httpUrl by remember { mutableStateOf("http://192.168.4.1/status") }
    var httpBody by remember { mutableStateOf("{\"relay\":1,\"state\":true}") }

    // MQTT state
    var brokerHost by remember { mutableStateOf("broker.hivemq.com") }
    var brokerPort by remember { mutableStateOf("1883") }
    var mqttTopic by remember { mutableStateOf("mechatools/esp32/cmd") }
    var mqttPayload by remember { mutableStateOf("RELAY1_ON") }

    fun appendLog(msg: String) {
        logs = (logs + msg).takeLast(30)
    }

    Scaffold(
        containerColor = MechaBg,
        topBar = {
            MechaTopBar(
                title = "Wi-Fi / HTTP / MQTT",
                subtitle = "ESP32 NETWORK CONTROLLER",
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
            TabRow(selectedTabIndex = selectedTab, containerColor = MechaSurface) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("HTTP REST") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("MQTT 3.1.1") })
            }

            if (selectedTab == 0) {
                MechaCard {
                    OutlinedTextField(
                        value = httpUrl,
                        onValueChange = { httpUrl = it },
                        label = { Text("Endpoint URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = httpBody,
                        onValueChange = { httpBody = it },
                        label = { Text("POST JSON Body") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                scope.launch {
                                    appendLog("[GET] $httpUrl")
                                    appendLog(WifiHttpClient.request(httpUrl, "GET"))
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("SEND GET") }
                        Button(
                            onClick = {
                                scope.launch {
                                    appendLog("[POST] $httpUrl")
                                    appendLog(WifiHttpClient.request(httpUrl, "POST", httpBody))
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = MechaEmerald)
                        ) { Text("SEND POST", color = MechaBg) }
                    }
                }
            } else {
                MechaCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = brokerHost,
                            onValueChange = { brokerHost = it },
                            label = { Text("Broker Host") },
                            singleLine = true,
                            modifier = Modifier.weight(2f)
                        )
                        OutlinedTextField(
                            value = brokerPort,
                            onValueChange = { brokerPort = it },
                            label = { Text("Port") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = mqttTopic,
                        onValueChange = { mqttTopic = it },
                        label = { Text("Topic") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = mqttPayload,
                        onValueChange = { mqttPayload = it },
                        label = { Text("Payload") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            scope.launch {
                                val p = brokerPort.toIntOrNull() ?: 1883
                                appendLog(QuickMqttClient.publish(brokerHost.trim(), p, mqttTopic.trim(), mqttPayload))
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("PUBLISH MQTT MESSAGE") }
                }
            }

            MechaCard {
                Text("RESPONSE / BROKER LOG", style = MaterialTheme.typography.labelMedium, color = MechaCyan)
                Spacer(Modifier.height(6.dp))
                logs.takeLast(12).forEach { line ->
                    Text(line, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = MechaTextSecondary)
                }
            }
        }
    }
}
