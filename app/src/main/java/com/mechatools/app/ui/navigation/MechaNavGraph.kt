package com.mechatools.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.mechatools.app.feature.calculators.*
import com.mechatools.app.feature.hardware.*
import com.mechatools.app.feature.sensors.*
import com.mechatools.app.ui.theme.*

@Composable
fun MechaNavGraph() {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentDest = backStack?.destination

    val topTabs = listOf(
        Triple("sensors_hub", "Sensors", Icons.Default.Sensors),
        Triple("hardware_hub", "Hardware", Icons.Default.DeveloperBoard),
        Triple("calc_hub", "Calculators", Icons.Default.Calculate)
    )
    val showBottomBar = topTabs.any { it.first == currentDest?.route }

    Scaffold(
        containerColor = MechaBg,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = MechaSurface) {
                    topTabs.forEach { (route, label, icon) ->
                        val selected = currentDest?.hierarchy?.any { it.route == route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MechaCyan,
                                selectedTextColor = MechaCyan,
                                unselectedIconColor = MechaTextSecondary,
                                unselectedTextColor = MechaTextSecondary,
                                indicatorColor = MechaSurfaceElevated
                            )
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "sensors_hub",
            modifier = Modifier.padding(padding)
        ) {
            // Sensors
            composable("sensors_hub") {
                SensorsHubScreen(
                    onOpenVibration = { navController.navigate("sensor_vibration") },
                    onOpenInclinometer = { navController.navigate("sensor_inclinometer") },
                    onOpenLight = { navController.navigate("sensor_light") },
                    onOpenSound = { navController.navigate("sensor_sound") },
                    onOpenMagnetometer = { navController.navigate("sensor_mag") },
                    onOpenCamera = { navController.navigate("sensor_camera") },
                    onOpenExtraSensors = { navController.navigate("sensor_extra") }
                )
            }
            composable("sensor_vibration") { VibrationFftScreen { navController.popBackStack() } }
            composable("sensor_inclinometer") { InclinometerScreen { navController.popBackStack() } }
            composable("sensor_light") { LightMeterScreen { navController.popBackStack() } }
            composable("sensor_sound") { SoundMeterScreen { navController.popBackStack() } }
            composable("sensor_mag") { MagnetometerScreen { navController.popBackStack() } }
            composable("sensor_camera") { CameraToolsScreen { navController.popBackStack() } }
            composable("sensor_extra") { ExtraSensorsScreen { navController.popBackStack() } }

            // Hardware
            composable("hardware_hub") {
                HardwareHubScreen(
                    onOpenBle = { navController.navigate("hw_ble") },
                    onOpenWifiMqtt = { navController.navigate("hw_wifi_mqtt") },
                    onOpenUsbSerial = { navController.navigate("hw_usb_serial") }
                )
            }
            composable("hw_ble") { BleControllerScreen { navController.popBackStack() } }
            composable("hw_wifi_mqtt") { WifiMqttScreen { navController.popBackStack() } }
            composable("hw_usb_serial") { UsbSerialScreen { navController.popBackStack() } }

            // Calculators
            composable("calc_hub") {
                CalculatorsHubScreen(
                    onOpenResistor = { navController.navigate("calc_resistor") },
                    onOpenOhmsLed = { navController.navigate("calc_ohms_led") },
                    onOpenDividerRcPwm = { navController.navigate("calc_divider_rc") },
                    onOpenStepperGear = { navController.navigate("calc_stepper_gear") },
                    onOpenPinouts = { navController.navigate("calc_pinouts") },
                    onOpenTapRpm = { navController.navigate("calc_tap_rpm") }
                )
            }
            composable("calc_resistor") { ResistorCalcScreen { navController.popBackStack() } }
            composable("calc_ohms_led") { OhmsLedCalcScreen { navController.popBackStack() } }
            composable("calc_divider_rc") { DividerRcPwmScreen { navController.popBackStack() } }
            composable("calc_stepper_gear") { StepperGearScreen { navController.popBackStack() } }
            composable("calc_pinouts") { PinoutCheatSheetScreen { navController.popBackStack() } }
            composable("calc_tap_rpm") { TapRpmScreen { navController.popBackStack() } }
        }
    }
}
