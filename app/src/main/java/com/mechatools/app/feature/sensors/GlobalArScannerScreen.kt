package com.mechatools.app.feature.sensors

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.SurfaceTexture
import android.hardware.camera2.*
import android.media.AudioManager
import android.media.ToneGenerator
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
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
import com.mechatools.app.feature.calculators.ResistorVisionAnalyzer
import com.mechatools.app.ui.components.MechaCard
import com.mechatools.app.ui.components.MechaTopBar
import com.mechatools.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

enum class ArMode(val label: String) {
    GLOBAL("Global AR"),
    SEARCH("Search & Find"),
    COUNTER("Bench Counter")
}

data class ArDetectedItem(
    val label: String,
    val category: String,
    val xFraction: Float,
    val yFraction: Float
)

object WorkbenchBeeper {
    private var toneGen: ToneGenerator? = null

    private fun getGen(): ToneGenerator? {
        if (toneGen == null) {
            toneGen = runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 90) }.getOrNull()
        }
        return toneGen
    }

    fun beepMatch() {
        runCatching { getGen()?.startTone(ToneGenerator.TONE_CDMA_CONFIRM, 180) }
    }

    fun beepCounted() {
        runCatching { getGen()?.startTone(ToneGenerator.TONE_PROP_BEEP, 120) }
    }
}

object GlobalComponentAnalyzer {
    /**
     * Combines axial resistor band decoding with fast HSV/contrast region classification
     * to detect Resistors, Capacitors, ICs/Chips, LEDs, and Relays/Modules in real time.
     */
    fun scanFrame(bmp: Bitmap): List<ArDetectedItem> {
        val found = mutableListOf<ArDetectedItem>()

        // 1. Axial Resistors (4-band) with exact Ohm value
        val resistors = ResistorVisionAnalyzer.analyzeBitmap(bmp, isFiveBand = false)
        resistors.forEach { r ->
            found.add(
                ArDetectedItem(
                    label = "Resistor ${r.valueText}",
                    category = "RESISTOR",
                    xFraction = 0.50f,
                    yFraction = r.yFraction
                )
            )
        }

        // 2. Scan 2x2 workbench zones for other common electronics components
        val w = bmp.width
        val h = bmp.height
        if (w < 80 || h < 80) return found

        val zones = listOf(
            Pair(0.32f, 0.35f),
            Pair(0.68f, 0.35f),
            Pair(0.32f, 0.65f),
            Pair(0.68f, 0.65f)
        )

        val hsv = FloatArray(3)
        zones.forEach { (xf, yf) ->
            // Skip if a resistor was already detected near this y
            if (found.any { kotlin.math.abs(it.yFraction - yf) < 0.08f && kotlin.math.abs(it.xFraction - xf) < 0.25f }) {
                return@forEach
            }
            val cx = (w * xf).toInt()
            val cy = (h * yf).toInt()
            var darkCount = 0
            var blueBlockCount = 0
            var vividColorCount = 0
            var metallicCount = 0
            var total = 0

            for (dy in -14..14 step 4) {
                for (dx in -14..14 step 4) {
                    val px = (cx + dx).coerceIn(0, w - 1)
                    val py = (cy + dy).coerceIn(0, h - 1)
                    AndroidColor.colorToHSV(bmp.getPixel(px, py), hsv)
                    total++
                    when {
                        hsv[2] < 0.16f -> darkCount++
                        hsv[0] in 190f..245f && hsv[1] > 0.45f && hsv[2] > 0.25f -> blueBlockCount++
                        hsv[1] > 0.72f && hsv[2] > 0.55f -> vividColorCount++
                        hsv[1] < 0.15f && hsv[2] in 0.55f..0.85f -> metallicCount++
                    }
                }
            }

            if (total == 0) return@forEach
            val darkRatio = darkCount.toFloat() / total
            val blueRatio = blueBlockCount.toFloat() / total
            val vividRatio = vividColorCount.toFloat() / total
            val metalRatio = metallicCount.toFloat() / total

            val detected = when {
                blueRatio > 0.42f -> ArDetectedItem("Relay / Blue Cap", "RELAY/CAP", xf, yf)
                darkRatio > 0.48f && metalRatio > 0.12f -> ArDetectedItem("Electrolytic Cap", "CAPACITOR", xf, yf)
                darkRatio > 0.60f -> ArDetectedItem("IC / Microcontroller", "IC", xf, yf)
                vividRatio > 0.45f -> ArDetectedItem("LED / Indicator", "LED", xf, yf)
                else -> null
            }
            if (detected != null) found.add(detected)
        }

        return found
    }
}

@SuppressLint("MissingPermission")
@Composable
fun GlobalArScannerScreen(onBack: () -> Unit) {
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

    var mode by remember { mutableStateOf(ArMode.GLOBAL) }
    var searchQuery by remember { mutableStateOf("") }
    var torchOn by remember { mutableStateOf(true) }

    var liveItems by remember { mutableStateOf<List<ArDetectedItem>>(emptyList()) }
    var searchMatched by remember { mutableStateOf(false) }

    // Bench Counter state
    var counterInventory by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var counterArmed by remember { mutableStateOf(true) }
    var lastCountedLabel by remember { mutableStateOf("Place a component under camera...") }

    var cameraDevice by remember { mutableStateOf<CameraDevice?>(null) }
    var captureSession by remember { mutableStateOf<CameraCaptureSession?>(null) }
    var previewBuilder by remember { mutableStateOf<CaptureRequest.Builder?>(null) }
    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }

    fun applyTorch() {
        val b = previewBuilder ?: return
        val s = captureSession ?: return
        b.set(
            CaptureRequest.FLASH_MODE,
            if (torchOn) CaptureRequest.FLASH_MODE_TORCH else CaptureRequest.FLASH_MODE_OFF
        )
        runCatching { s.setRepeatingRequest(b.build(), null, null) }
    }

    LaunchedEffect(torchOn) { applyTorch() }

    // Live frame analysis loop (~4 FPS)
    LaunchedEffect(hasPermission, mode, searchQuery) {
        if (!hasPermission) return@LaunchedEffect
        var lastBeepMs = 0L
        var emptyStreak = 0

        while (isActive) {
            val tv = textureViewRef
            if (tv != null && tv.isAvailable) {
                val bmp = runCatching { tv.getBitmap(320, 240) }.getOrNull()
                if (bmp != null) {
                    val items = GlobalComponentAnalyzer.scanFrame(bmp)
                    bmp.recycle()
                    liveItems = items

                    val now = System.currentTimeMillis()

                    // SEARCH MODE: Match query -> Green glow + Beep!
                    if (mode == ArMode.SEARCH && searchQuery.isNotBlank()) {
                        val q = searchQuery.trim().lowercase()
                        val matched = items.any {
                            it.label.lowercase().contains(q) || it.category.lowercase().contains(q)
                        }
                        searchMatched = matched
                        if (matched && now - lastBeepMs > 900L) {
                            WorkbenchBeeper.beepMatch()
                            lastBeepMs = now
                        }
                    } else {
                        searchMatched = false
                    }

                    // COUNTER MODE: Detect -> Beep & Count -> Wait until removed -> Ready for next!
                    if (mode == ArMode.COUNTER) {
                        val primary = items.firstOrNull()
                        if (primary != null) {
                            emptyStreak = 0
                            if (counterArmed) {
                                counterArmed = false
                                WorkbenchBeeper.beepCounted()
                                counterInventory = counterInventory.toMutableMap().apply {
                                    put(primary.label, (get(primary.label) ?: 0) + 1)
                                }
                                lastCountedLabel = "Counted: ${primary.label} — Remove part for next"
                            }
                        } else {
                            emptyStreak++
                            if (emptyStreak >= 2 && !counterArmed) {
                                counterArmed = true
                                lastCountedLabel = "Ready — Place next component"
                            }
                        }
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

    val frameBorderColor = when {
        mode == ArMode.SEARCH && searchMatched -> MechaEmerald
        mode == ArMode.COUNTER && !counterArmed -> MechaAmber
        else -> MechaCyan.copy(alpha = 0.6f)
    }

    // Live inventory for bottom menu
    val displayedInventory: List<Pair<String, Int>> = if (mode == ArMode.COUNTER) {
        counterInventory.entries.map { it.key to it.value }
    } else {
        liveItems.groupingBy { it.label }.eachCount().entries.map { it.key to it.value }
    }

    Scaffold(
        containerColor = MechaBg,
        topBar = {
            MechaTopBar(
                title = "Global AR Workbench",
                subtitle = "DETECT • SEARCH & BEEP • BENCH COUNTER",
                onBack = onBack
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Mode Selector
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ArMode.entries.forEach { m ->
                    FilterChip(
                        selected = mode == m,
                        onClick = { mode = m },
                        label = { Text(m.label, fontSize = 12.sp) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (mode == ArMode.SEARCH) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search: 10k, 470, Capacitor, IC, LED, Relay...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MechaCyan) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (!hasPermission) {
                MechaCard(borderColor = MechaAmber) {
                    Text("Camera Permission Required", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Button(onClick = { permLauncher.launch(Manifest.permission.CAMERA) }) {
                        Text("GRANT CAMERA ACCESS")
                    }
                }
            } else {
                // Live AR Camera Viewport
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(270.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(if (searchMatched) 3.dp else 1.5.dp, frameBorderColor, RoundedCornerShape(12.dp))
                ) {
                    val boxW = maxWidth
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
                                        val bgThread = HandlerThread("GlobalArCam").apply { start() }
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
                                                            applyTorch()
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

                    // AR Reticle Overlay
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(
                            color = frameBorderColor.copy(alpha = 0.45f),
                            topLeft = Offset(size.width * 0.12f, size.height * 0.15f),
                            size = androidx.compose.ui.geometry.Size(size.width * 0.76f, size.height * 0.70f),
                            style = Stroke(2f)
                        )
                    }

                    // Floating AR Labels directly above each detected component
                    liveItems.forEach { item ->
                        val isTarget = mode == ArMode.SEARCH && searchQuery.isNotBlank() &&
                            (item.label.lowercase().contains(searchQuery.trim().lowercase()) ||
                                item.category.lowercase().contains(searchQuery.trim().lowercase()))

                        val badgeColor = if (isTarget) MechaEmerald else MechaCyan
                        val xOff = (boxW * item.xFraction - 68.dp).coerceIn(8.dp, boxW - 140.dp)
                        val yOff = (boxH * item.yFraction - 30.dp).coerceIn(8.dp, boxH - 36.dp)

                        Box(
                            modifier = Modifier
                                .offset(x = xOff, y = yOff)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isTarget) MechaEmerald else MechaBg.copy(alpha = 0.88f))
                                .border(1.5.dp, badgeColor, RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = item.label,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = if (isTarget) MechaBg else badgeColor
                            )
                        }
                    }

                    // Torch Toggle floating button
                    Button(
                        onClick = { torchOn = !torchOn },
                        modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (torchOn) MechaAmber else MechaSurfaceElevated
                        )
                    ) {
                        Text(if (torchOn) "LED ON" else "LED OFF", color = if (torchOn) MechaBg else MechaTextPrimary, fontSize = 11.sp)
                    }
                }

                // Counter Status Bar
                if (mode == ArMode.COUNTER) {
                    MechaCard(borderColor = if (counterArmed) MechaEmerald else MechaAmber) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = lastCountedLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (counterArmed) MechaEmerald else MechaAmber,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(onClick = {
                                counterInventory = emptyMap()
                                counterArmed = true
                                lastCountedLabel = "Counter reset — Place component"
                            }) {
                                Text("RESET", fontSize = 11.sp)
                            }
                        }
                    }
                }

                // Bottom Live Inventory / BOM Menu
                MechaCard(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (mode == ArMode.COUNTER) "COUNTED PARTS INVENTORY" else "LIVE DETECTED COMPONENTS",
                            style = MaterialTheme.typography.labelMedium,
                            color = MechaCyan
                        )
                        Text(
                            text = "TOTAL: ${displayedInventory.sumOf { it.second }}",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = MechaAmber
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    if (displayedInventory.isEmpty()) {
                        Text(
                            text = "Point camera at resistors, capacitors, ICs, LEDs, or relays...",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(displayedInventory) { (name, qty) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MechaSurfaceElevated)
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(name, style = MaterialTheme.typography.titleMedium, color = MechaTextPrimary)
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MechaEmerald.copy(alpha = 0.2f)
                                    ) {
                                        Text(
                                            text = "×$qty",
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = MechaEmerald,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
