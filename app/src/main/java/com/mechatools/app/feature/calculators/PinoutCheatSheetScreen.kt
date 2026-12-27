package com.mechatools.app.feature.calculators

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

@Composable
fun PinoutCheatSheetScreen(onBack: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf("ESP32", "Arduino", "STM32", "Buses")

    Scaffold(
        containerColor = MechaBg,
        topBar = {
            MechaTopBar(
                title = "Pinout Cheat Sheet",
                subtitle = "MCU PINOUTS & SERIAL BUSES",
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
            TabRow(selectedTabIndex = tab, containerColor = MechaSurface) {
                tabs.forEachIndexed { idx, title ->
                    Tab(selected = tab == idx, onClick = { tab = idx }, text = { Text(title) })
                }
            }

            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (tab) {
                    0 -> {
                        MechaCard(borderColor = MechaRed) {
                            Text("⚠ ESP32 STRAPPING PINS (AVOID FOR RELAYS)", style = MaterialTheme.typography.labelMedium, color = MechaRed)
                            Spacer(Modifier.height(6.dp))
                            PinLine("GPIO 0", "Boot mode (LOW = Download, pull-up internal)")
                            PinLine("GPIO 2", "Must be LOW/floating during flash boot")
                            PinLine("GPIO 5", "Timing of SDIO Slave (pull-up)")
                            PinLine("GPIO 12", "Flash voltage (HIGH = 1.8V -> boot fail!)")
                            PinLine("GPIO 15", "Silences boot log if LOW")
                        }
                        MechaCard {
                            Text("ESP32 DEVKIT SAFE PERIPHERALS", style = MaterialTheme.typography.labelMedium, color = MechaCyan)
                            Spacer(Modifier.height(6.dp))
                            PinLine("I2C Default", "SDA = GPIO 21 | SCL = GPIO 22")
                            PinLine("VSPI", "MOSI=23, MISO=19, SCK=18, CS=5")
                            PinLine("UART2", "RX2 = GPIO 16 | TX2 = GPIO 17")
                            PinLine("Input Only", "GPIO 34, 35, 36 (VP), 39 (VN) — No pull-up!")
                            PinLine("ADC1 (Wi-Fi OK)", "GPIO 32, 33, 34, 35, 36, 39")
                        }
                    }
                    1 -> {
                        MechaCard {
                            Text("ARDUINO UNO / NANO (ATmega328P — 5V)", style = MaterialTheme.typography.labelMedium, color = MechaCyan)
                            Spacer(Modifier.height(6.dp))
                            PinLine("PWM (~)", "D3, D5, D6, D9, D10, D11")
                            PinLine("Ext Interrupts", "D2 (INT0), D3 (INT1)")
                            PinLine("UART", "D0 (RX), D1 (TX)")
                            PinLine("I2C", "A4 (SDA), A5 (SCL)")
                            PinLine("SPI", "D10 (SS), D11 (MOSI), D12 (MISO), D13 (SCK)")
                            PinLine("Nano Only", "A6, A7 (Analog Input ONLY)")
                        }
                    }
                    2 -> {
                        MechaCard {
                            Text("STM32F103C8T6 BLUE PILL (3.3V)", style = MaterialTheme.typography.labelMedium, color = MechaPurple)
                            Spacer(Modifier.height(6.dp))
                            PinLine("UART1", "PA9 (TX), PA10 (RX) — 5V Tolerant")
                            PinLine("I2C1", "PB6 (SCL), PB7 (SDA)")
                            PinLine("SPI1", "PA4 (NSS), PA5 (SCK), PA6 (MISO), PA7 (MOSI)")
                            PinLine("CAN Bus", "PA11 (RX), PA12 (TX) — shared w/ USB")
                            PinLine("SWD Debug", "SWDIO, SWCLK, GND, 3.3V")
                        }
                    }
                    3 -> {
                        MechaCard {
                            Text("INDUSTRIAL & EMBEDDED BUSES", style = MaterialTheme.typography.labelMedium, color = MechaAmber)
                            Spacer(Modifier.height(6.dp))
                            PinLine("I2C", "2-wire (SDA/SCL). Needs 4.7kΩ pull-ups to VCC.")
                            PinLine("SPI", "4-wire (MOSI/MISO/SCK/CS). Full-duplex, high speed.")
                            PinLine("UART", "Cross TX↔RX + common GND. Match baud (115200 8N1).")
                            PinLine("RS-485", "Differential A(+) & B(-). 120Ω termination at both ends.")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PinLine(pin: String, desc: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(
            text = pin,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            color = MechaAmber,
            modifier = Modifier.width(120.dp)
        )
        Text(
            text = desc,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            color = MechaTextPrimary,
            modifier = Modifier.weight(1f)
        )
    }
}
