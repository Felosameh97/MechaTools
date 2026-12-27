package com.mechatools.app.feature.calculators

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.SurfaceTexture
import android.hardware.camera2.*
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.mechatools.app.ui.components.MechaCard
import com.mechatools.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale
import kotlin.math.abs

data class DetectedResistor(
    val yFraction: Float,
    val bands: List<Int>,
    val valueText: String
)

object ResistorVisionAnalyzer {
    /**
     * Classifies an RGB pixel into a resistor color index (0..11) matching `resistorColors`,
     * or -1 if it looks like the resistor ceramic body / background.
     */
    private fun classifyPixel(rgb: Int, bodyHue: Float, bodySat: Float, bodyVal: Float): Int {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(rgb, hsv)
        val h = hsv[0]
        val s = hsv[1]
        val v = hsv[2]

        // Reject pixels too close to the ceramic body color
        val dh = minOf(abs(h - bodyHue), 360f - abs(h - bodyHue))
        if (dh < 14f && abs(s - bodySat) < 0.14f && abs(v - bodyVal) < 0.16f) {
            return -1
        }

        // Achromatic colors: Black, Grey, White, Silver
        if (v < 0.18f) return 0 // Black
        if (s < 0.18f) {
            return when {
                v > 0.80f -> 9 // White
                v > 0.52f -> 11 // Silver
                else -> 8 // Grey
            }
        }

        // Chromatic colors by Hue
        return when {
            (h < 12f || h >= 342f) && v < 0.45f -> 1 // Brown
            (h < 15f || h >= 340f) -> 2 // Red
            h in 15f..36f && v < 0.50f -> 1 // Brown
            h in 15f..38f -> 3 // Orange
            h in 38f..52f && s < 0.65f -> 10 // Gold
            h in 38f..68f -> 4 // Yellow
            h in 68f..165f -> 5 // Green
            h in 165f..255f -> 6 // Blue
            h in 255f..340f -> 7 // Violet
            else -> -1
        }
    }

    /**
     * Scans 3 horizontal tracks (top, center, bottom) inside the camera preview bitmap
     * to detect up to 3 resistors aligned horizontally and decode their band values.
     */
    fun analyzeBitmap(bmp: Bitmap, isFiveBand: Boolean): List<DetectedResistor> {
        val w = bmp.width
        val h = bmp.height
        if (w < 60 || h < 60) return emptyList()

        val tracks = listOf(0.32f, 0.50f, 0.68f)
        val xStart = (w * 0.18f).toInt()
        val xEnd = (w * 0.82f).toInt()
        val results = mutableListOf<DetectedResistor>()

        for (yf in tracks) {
            val cy = (h * yf).toInt().coerceIn(4, h - 5)

            // Estimate body color from median-like sample at left/right edges of track
            val bodySample = bmp.getPixel((w * 0.20f).toInt(), cy)
            val bodyHsv = FloatArray(3)
            AndroidColor.colorToHSV(bodySample, bodyHsv)

            // Run-length encode classified color bands along the scanline
            val detectedBands = mutableListOf<Int>()
            var currentColor = -1
            var runLen = 0
            val minRun = ((xEnd - xStart) * 0.025f).toInt().coerceAtLeast(3)

            for (x in xStart until xEnd step 2) {
                // Average 3 vertical pixels for noise reduction
                val c = bmp.getPixel(x, cy)
                val cls = classifyPixel(c, bodyHsv[0], bodyHsv[1], bodyHsv[2])
                if (cls == currentColor) {
                    runLen++
                } else {
                    if (currentColor != -1 && runLen >= minRun) {
                        if (detectedBands.lastOrNull() != currentColor) {
                            detectedBands.add(currentColor)
                        }
                    }
                    currentColor = cls
                    runLen = 1
                }
            }
            if (currentColor != -1 && runLen >= minRun && detectedBands.lastOrNull() != currentColor) {
                detectedBands.add(currentColor)
            }

            val needed = if (isFiveBand) 5 else 4
            if (detectedBands.size >= needed) {
                val bands = detectedBands.take(needed)
                val decoded = decodeBands(bands, isFiveBand)
                if (decoded != null) {
                    results.add(DetectedResistor(yf, bands, decoded))
                }
            }
        }
        return results
    }

    private fun decodeBands(bands: List<Int>, isFiveBand: Boolean): String? {
        if (isFiveBand && bands.size >= 5) {
            val d1 = resistorColors[bands[0]].digit
            val d2 = resistorColors[bands[1]].digit
            val d3 = resistorColors[bands[2]].digit
            if (d1 < 0 || d2 < 0 || d3 < 0) return null
            val mult = resistorColors[bands[3]].mult
            val tol = resistorColors[bands[4]].tol ?: "±1%"
            return "${formatOhms((d1 * 100 + d2 * 10 + d3) * mult)} $tol"
        } else if (!isFiveBand && bands.size >= 4) {
            val d1 = resistorColors[bands[0]].digit
            val d2 = resistorColors[bands[1]].digit
            if (d1 < 0 || d2 < 0) return null
            val mult = resistorColors[bands[2]].mult
            val tol = resistorColors[bands[3]].tol ?: "±5%"
            return "${formatOhms((d1 * 10 + d2) * mult)} $tol"
        }
        return null
    }
}

@SuppressLint("MissingPermission")
@Composable
fun ResistorCameraScannerPanel(
    isFiveBand: Boolean,
    onApplyDetected: (List<Int>) -> Unit
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    if (!hasPermission) {
        MechaCard(borderColor = MechaAmber) {
            Text("Camera Permission Required", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                "Grant CAMERA access to point at resistors and display their decoded Ohm values live above each resistor.",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(10.dp))
            Button(onClick = { permLauncher.launch(Manifest.permission.CAMERA) }) {
                Text("GRANT CAMERA ACCESS")
            }
        }
        return
    }

    var torchOn by remember { mutableStateOf(true) }
    var zoomLevel by remember { mutableFloatStateOf(2.0f) }
    var isFrozen by remember { mutableStateOf(false) }
    var maxZoom by remember { mutableFloatStateOf(4f) }
    var sensorRect by remember { mutableStateOf<android.graphics.Rect?>(null) }
    var cameraDevice by remember { mutableStateOf<CameraDevice?>(null) }
    var captureSession by remember { mutableStateOf<CameraCaptureSession?>(null) }
    var previewBuilder by remember { mutableStateOf<CaptureRequest.Builder?>(null) }
    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }

    var detectedList by remember { mutableStateOf<List<DetectedResistor>>(emptyList()) }

    fun updateCameraParams() {
        val b = previewBuilder ?: return
        val s = captureSession ?: return
        val r = sensorRect
        b.set(
            CaptureRequest.FLASH_MODE,
            if (torchOn) CaptureRequest.FLASH_MODE_TORCH else CaptureRequest.FLASH_MODE_OFF
        )
        if (r != null && zoomLevel > 1f) {
            val cw = (r.width() / zoomLevel).toInt()
            val ch = (r.height() / zoomLevel).toInt()
            val left = (r.width() - cw) / 2
            val top = (r.height() - ch) / 2
            b.set(CaptureRequest.SCALER_CROP_REGION, android.graphics.Rect(left, top, left + cw, top + ch))
        } else if (r != null) {
            b.set(CaptureRequest.SCALER_CROP_REGION, r)
        }
        runCatching { s.setRepeatingRequest(b.build(), null, null) }
    }

    LaunchedEffect(torchOn, zoomLevel) { updateCameraParams() }

    // Periodic frame sampling (~4 FPS) for live AR resistor decoding
    LaunchedEffect(isFrozen, isFiveBand) {
        while (isActive) {
            if (!isFrozen) {
                val tv = textureViewRef
                if (tv != null && tv.isAvailable) {
                    val bmp = runCatching { tv.getBitmap(320, 240) }.getOrNull()
                    if (bmp != null) {
                        val res = ResistorVisionAnalyzer.analyzeBitmap(bmp, isFiveBand)
                        if (res.isNotEmpty()) detectedList = res
                        bmp.recycle()
                    }
                }
            }
            delay(250L)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { captureSession?.close() }
            runCatching { cameraDevice?.close() }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, MechaCyan.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
        ) {
            val boxH = maxHeight

            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    TextureView(ctx).also { tv ->
                        textureViewRef = tv
                        tv.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                            override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                                val mgr = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                                val camId = mgr.cameraIdList.firstOrNull {
                                    mgr.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) ==
                                        CameraCharacteristics.LENS_FACING_BACK
                                } ?: return
                                val chars = mgr.getCameraCharacteristics(camId)
                                maxZoom = (chars.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 4f).coerceAtLeast(1f)
                                sensorRect = chars.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)

                                val bgThread = HandlerThread("ResistorCam").apply { start() }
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
                                                    updateCameraParams()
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

            // Alignment scanline guides (3 horizontal tracks)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val x1 = size.width * 0.18f
                val x2 = size.width * 0.82f
                listOf(0.32f, 0.50f, 0.68f).forEach { yf ->
                    val y = size.height * yf
                    drawLine(
                        color = MechaCyan.copy(alpha = 0.45f),
                        start = Offset(x1, y),
                        end = Offset(x2, y),
                        strokeWidth = 2f
                    )
                }
                drawRect(
                    color = MechaAmber.copy(alpha = 0.5f),
                    topLeft = Offset(x1, size.height * 0.22f),
                    size = androidx.compose.ui.geometry.Size(x2 - x1, size.height * 0.56f),
                    style = Stroke(2f)
                )
            }

            // Floating AR value tags drawn directly ABOVE each detected resistor
            detectedList.forEach { det ->
                val tagY = (boxH * det.yFraction - 34.dp).coerceAtLeast(6.dp)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = tagY)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MechaBg.copy(alpha = 0.88f))
                        .border(1.5.dp, MechaEmerald, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = det.valueText,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MechaEmerald
                    )
                }
            }
        }

        MechaCard {
            Text(
                text = "Align 1–3 resistors horizontally on the cyan scanlines. Keep LED ON for accurate color detection.",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("ZOOM ${String.format(Locale.US, "%.1fx", zoomLevel)}", style = MaterialTheme.typography.labelSmall, color = MechaCyan)
                Slider(
                    value = zoomLevel,
                    onValueChange = { zoomLevel = it },
                    valueRange = 1f..maxZoom,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { torchOn = !torchOn },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = if (torchOn) MechaAmber else MechaSurfaceElevated)
                ) {
                    Text(if (torchOn) "LED ON" else "LED OFF", color = if (torchOn) MechaBg else MechaTextPrimary)
                }
                Button(
                    onClick = { isFrozen = !isFrozen },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = if (isFrozen) MechaRed else MechaCyan)
                ) {
                    Text(if (isFrozen) "UNFREEZE" else "HOLD", color = MechaBg)
                }
                if (detectedList.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { onApplyDetected(detectedList.first().bands) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("USE")
                    }
                }
            }
        }
    }
}
