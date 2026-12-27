package com.mechatools.app.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.mechatools.app.core.AppUpdateInfo
import com.mechatools.app.core.AppUpdater
import com.mechatools.app.feature.calculators.*
import com.mechatools.app.feature.hardware.*
import com.mechatools.app.feature.sensors.*
import com.mechatools.app.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun MechaNavGraph() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentDest = backStack?.destination

    var updateInfo by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var isDownloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        val info = AppUpdater.checkForUpdate(context)
        if (info?.isUpdateAvailable == true) {
            updateInfo = info
        }
    }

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
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            // In-App OTA Update Banner (auto-appears when a newer GitHub Release exists)
            val available = updateInfo
            if (available != null) {
                Surface(
                    color = MechaSurfaceElevated,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.SystemUpdate, contentDescription = "Update", tint = MechaEmerald)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Update v${available.latestVersion} Ready!",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MechaEmerald
                                )
                                Text(
                                    text = "Installed: v${available.currentVersion}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Button(
                                enabled = !isDownloading,
                                onClick = {
                                    isDownloading = true
                                    scope.launch {
                                        AppUpdater.downloadAndInstall(context, available.downloadUrl) { p ->
                                            downloadProgress = p
                                        }
                                        isDownloading = false
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MechaEmerald)
                            ) {
                                Text(
                                    if (isDownloading) "${(downloadProgress * 100).toInt()}%" else "UPDATE",
                                    color = MechaBg
                                )
                            }
                        }
                        if (isDownloading) {
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { downloadProgress },
                                modifier = Modifier.fillMaxWidth(),
                                color = MechaEmerald,
                                trackColor = MechaBg
                            )
                        }
                    }
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                NavHost(
                    navController = navController,
                    startDestination = "sensors_hub"
                ) {
                    // Sensors
                    composable("sensors_hub") {
                        SensorsHubScreen(
                            onOpenGlobalAr = { navController.navigate("sensor_global_ar") },
                            onOpenVibration = { navController.navigate("sensor_vibration") },
                            onOpenInclinometer = { navController.navigate("sensor_inclinometer") },
                            onOpenLight = { navController.navigate("sensor_light") },
                            onOpenSound = { navController.navigate("sensor_sound") },
                            onOpenMagnetometer = { navController.navigate("sensor_mag") },
                            onOpenCamera = { navController.navigate("sensor_camera") },
                            onOpenExtraSensors = { navController.navigate("sensor_extra") }
                        )
                    }
                    composable("sensor_global_ar") { GlobalArScannerScreen { navController.popBackStack() } }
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
    }
}
