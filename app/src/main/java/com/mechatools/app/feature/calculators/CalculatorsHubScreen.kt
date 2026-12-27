package com.mechatools.app.feature.calculators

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
fun CalculatorsHubScreen(
    onOpenResistor: () -> Unit,
    onOpenOhmsLed: () -> Unit,
    onOpenDividerRcPwm: () -> Unit,
    onOpenStepperGear: () -> Unit,
    onOpenPinouts: () -> Unit,
    onOpenTapRpm: () -> Unit
) {
    Scaffold(
        containerColor = MechaBg,
        topBar = {
            MechaTopBar(
                title = "Calculators & Reference",
                subtitle = "MECHATRONICS ENGINEERING HANDBOOK"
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
                    title = "Resistor Color Code & SMD Decoder",
                    subtitle = "4-band & 5-band axial resistors + SMD 3/4-digit & R-notation decoder",
                    icon = Icons.Default.Palette,
                    accent = MechaAmber,
                    badge = "Ω",
                    onClick = onOpenResistor
                )
            }
            item {
                ToolMenuCard(
                    title = "Ohm's Law, Power & LED Resistor",
                    subtitle = "V/I/R/P solver + LED series resistor with 3.3V / 5V / 12V / 24V PLC presets",
                    icon = Icons.Default.Bolt,
                    accent = MechaCyan,
                    badge = "V=IR",
                    onClick = onOpenOhmsLed
                )
            }
            item {
                ToolMenuCard(
                    title = "Voltage Divider, RC Filter & PWM",
                    subtitle = "Loaded/unloaded divider, RC cutoff frequency fc & PWM duty/bit converter",
                    icon = Icons.Default.Tune,
                    accent = MechaEmerald,
                    badge = "RC/PWM",
                    onClick = onOpenDividerRcPwm
                )
            }
            item {
                ToolMenuCard(
                    title = "Stepper Steps/mm & Gear Ratio",
                    subtitle = "Belt & leadscrew steps/mm (CNC/3D printer) + gearbox RPM & torque ratio",
                    icon = Icons.Default.Settings,
                    accent = MechaPurple,
                    badge = "CNC",
                    onClick = onOpenStepperGear
                )
            }
            item {
                ToolMenuCard(
                    title = "Pinout Cheat Sheet",
                    subtitle = "ESP32 DevKit + Strapping Pins, Arduino Uno/Nano, STM32, I2C/SPI/UART/RS485",
                    icon = Icons.Default.Memory,
                    accent = MechaRed,
                    badge = "REF",
                    onClick = onOpenPinouts
                )
            }
            item {
                ToolMenuCard(
                    title = "Tap-to-RPM / Cycle Time",
                    subtitle = "Tap in sync with machine strokes or rotations to measure RPM, Hz & cycle ms",
                    icon = Icons.Default.TouchApp,
                    accent = MechaCyan,
                    badge = "TAP",
                    onClick = onOpenTapRpm
                )
            }
        }
    }
}
