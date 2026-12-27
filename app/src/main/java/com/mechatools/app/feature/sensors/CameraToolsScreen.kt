package com.mechatools.app.feature.sensors

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.SurfaceTexture
import android.hardware.camera2.*
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.mechatools.app.ui.components.MechaCard
import com.mechatools.app.ui.components.MechaTopBar
import com.mechatools.app.ui.components.ReadoutTile
import com.mechatools.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale

@Composable
fun CameraToolsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Stroboscope, 1 = PCB Magnifier
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    Scaffold(
        containerColor = MechaBg,
        topBar = {
            MechaTopBar(
                title = "Camera & Optical Tools",
                subtitle = "STROBOSCOPE TACHOMETER • PCB MAGNIFIER",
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
            TabRow(selectedTabIndex = selectedTab, containerColor = MechaSurface) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Stroboscope RPM") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("PCB Magnifier") })
            }

            if (selectedTab == 0) {
                StroboscopePanel(context)
            } else {
                if (!hasCameraPermission) {
                    MechaCard(borderColor = MechaAmber) {
                        Text("Camera Permission Required", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Grant CAMERA permission to inspect PCBs, SMD markings, and solder joints with zoom & crosshair.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = { permLauncher.launch(Manifest.permission.CAMERA) }) {
                            Text("GRANT CAMERA ACCESS")
                        }
                    }
                } else {
                    PcbMagnifierPanel(context)
                }
            }
        }
    }
}

@Composable
private fun StroboscopePanel(context: Context) {
    var freqHz by remember { mutableFloatStateOf(10f) } // 1..40 Hz (60..2400 RPM)
    var isRunning by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Ready — Point flash at spinning shaft/fan") }

    val rpm = freqHz * 60f

    LaunchedEffect(isRunning, freqHz) {
        val camMgr = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val backCamId = runCatching {
            camMgr.cameraIdList.firstOrNull { id ->
                val chars = camMgr.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                    chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            } ?: camMgr.cameraIdList.firstOrNull()
        }.getOrNull()

        if (!isRunning || backCamId == null) {
            if (backCamId != null) runCatching { camMgr.setTorchMode(backCamId, false) }
            return@LaunchedEffect
        }

        try {
            statusText = "Strobe Active @ ${String.format(Locale.US, "%.1f Hz", freqHz)}"
            while (isActive && isRunning) {
                val periodMs = (1000.0 / freqHz).toLong().coerceAtLeast(25L)
                val onMs = (periodMs * 0.25).toLong().coerceAtLeast(10L)
                val offMs = (periodMs - onMs).coerceAtLeast(10L)
                runCatching { camMgr.setTorchMode(backCamId, true) }
                delay(onMs)
                runCatching { camMgr.setTorchMode(backCamId, false) }
                delay(offMs)
            }
        } finally {
            runCatching { camMgr.setTorchMode(backCamId, false) }
        }
    }

    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ReadoutTile(
                label = "Strobe Freq",
                value = String.format(Locale.US, "%.1f", freqHz),
                unit = "Hz",
                accent = MechaCyan,
                modifier = Modifier.weight(1f)
            )
            ReadoutTile(
                label = "Sync Speed",
                value = String.format(Locale.US, "%.0f", rpm),
                unit = "RPM",
                accent = MechaAmber,
                modifier = Modifier.weight(1f)
            )
        }

        MechaCard {
            Text("ADJUST FREQUENCY (1 – 35 Hz / 60 – 2100 RPM)", style = MaterialTheme.typography.labelMedium, color = MechaCyan)
            Spacer(Modifier.height(6.dp))
            Slider(
                value = freqHz,
                onValueChange = { freqHz = it },
                valueRange = 1f..35f
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { freqHz = (freqHz - 0.5f).coerceAtLeast(1f) }, modifier = Modifier.weight(1f)) {
                    Text("-0.5 Hz")
                }
                OutlinedButton(onClick = { freqHz = (freqHz + 0.5f).coerceAtMost(35f) }, modifier = Modifier.weight(1f)) {
                    Text("+0.5 Hz")
                }
                OutlinedButton(onClick = { freqHz = (freqHz * 2f).coerceAtMost(35f) }, modifier = Modifier.weight(1f)) {
                    Text("×2")
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(statusText, style = MaterialTheme.typography.bodyMedium)
        }

        Button(
            onClick = { isRunning = !isRunning },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isRunning) MechaRed else MechaEmerald
            )
        ) {
            Text(if (isRunning) "STOP STROBOSCOPE" else "START STROBOSCOPE FLASH")
        }

        MechaCard {
            Text("HOW TO MEASURE RPM", style = MaterialTheme.typography.labelMedium, color = MechaAmber)
            Spacer(Modifier.height(4.dp))
            Text(
                "Mark a single reference spot on the spinning shaft/fan. Adjust Hz until the mark appears stationary (frozen). That RPM is the true shaft speed (or an integer multiple — use ×2 to verify).",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun PcbMagnifierPanel(context: Context) {
    var torchOn by remember { mutableStateOf(false) }
    var zoomLevel by remember { mutableFloatStateOf(1f) }
    var cameraDevice by remember { mutableStateOf<CameraDevice?>(null) }
    var captureSession by remember { mutableStateOf<CameraCaptureSession?>(null) }
    var previewBuilder by remember { mutableStateOf<CaptureRequest.Builder?>(null) }
    var maxZoom by remember { mutableFloatStateOf(4f) }
    var sensorArrayRect by remember { mutableStateOf<android.graphics.Rect?>(null) }

    fun updatePreview() {
        val builder = previewBuilder ?: return
        val session = captureSession ?: return
        val rect = sensorArrayRect
        builder.set(
            CaptureRequest.FLASH_MODE,
            if (torchOn) CaptureRequest.FLASH_MODE_TORCH else CaptureRequest.FLASH_MODE_OFF
        )
        if (rect != null && zoomLevel > 1f) {
            val cropW = (rect.width() / zoomLevel).toInt()
            val cropH = (rect.height() / zoomLevel).toInt()
            val left = (rect.width() - cropW) / 2
            val top = (rect.height() - cropH) / 2
            builder.set(CaptureRequest.SCALER_CROP_REGION, android.graphics.Rect(left, top, left + cropW, top + cropH))
        } else if (rect != null) {
            builder.set(CaptureRequest.SCALER_CROP_REGION, rect)
        }
        runCatching { session.setRepeatingRequest(builder.build(), null, null) }
    }

    LaunchedEffect(torchOn, zoomLevel) {
        updatePreview()
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { captureSession?.close() }
            runCatching { cameraDevice?.close() }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    TextureView(ctx).apply {
                        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                            override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                                val mgr = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                                val camId = mgr.cameraIdList.firstOrNull {
                                    mgr.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) ==
                                        CameraCharacteristics.LENS_FACING_BACK
                                } ?: return
                                val chars = mgr.getCameraCharacteristics(camId)
                                maxZoom = (chars.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 4f).coerceAtLeast(1f)
                                sensorArrayRect = chars.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)

                                val bgThread = HandlerThread("MechaCam").apply { start() }
                                val bgHandler = Handler(bgThread.looper)

                                runCatching {
                                    mgr.openCamera(camId, object : CameraDevice.StateCallback() {
                                        override fun onOpened(cam: CameraDevice) {
                                            cameraDevice = cam
                                            val surface = Surface(st)
                                            val req = cam.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                                                addTarget(surface)
                                                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                                            }
                                            previewBuilder = req
                                            @Suppress("DEPRECATION")
                                            cam.createCaptureSession(listOf(surface), object : CameraCaptureSession.StateCallback() {
                                                override fun onConfigured(session: CameraCaptureSession) {
                                                    captureSession = session
                                                    updatePreview()
                                                }
                                                override fun onConfigureFailed(session: CameraCaptureSession) = Unit
                                            }, bgHandler)
                                        }
                                        override fun onDisconnected(cam: CameraDevice) { cam.close() }
                                        override fun onError(cam: CameraDevice, error: Int) { cam.close() }
                                    }, bgHandler)
                                }
                            }
                            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) = Unit
                            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean = true
                            override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                        }
                    }
                }
            )
            // Reticle overlay for SMD / IC inspection
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                drawCircle(MechaCyan.copy(alpha = 0.7f), 28f, Offset(cx, cy), style = Stroke(2f))
                drawLine(MechaCyan.copy(alpha = 0.7f), Offset(cx - 42f, cy), Offset(cx + 42f, cy), 1.5f)
                drawLine(MechaCyan.copy(alpha = 0.7f), Offset(cx, cy - 42f), Offset(cx, cy + 42f), 1.5f)
            }
        }

        MechaCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("ZOOM ${String.format(Locale.US, "%.1fx", zoomLevel)}", style = MaterialTheme.typography.labelMedium, color = MechaCyan)
                Slider(
                    value = zoomLevel,
                    onValueChange = { zoomLevel = it },
                    valueRange = 1f..maxZoom,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { torchOn = !torchOn },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (torchOn) MechaAmber else MechaSurfaceElevated
                    )
                ) {
                    Text(if (torchOn) "LED ON" else "LED OFF", color = if (torchOn) MechaBg else MechaTextPrimary)
                }
            }
        }
    }
}
