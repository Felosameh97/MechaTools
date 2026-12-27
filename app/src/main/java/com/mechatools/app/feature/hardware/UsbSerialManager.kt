package com.mechatools.app.feature.hardware

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.usb.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

class UsbSerialManager(private val context: Context) {
    private val usbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager
    private var connection: UsbDeviceConnection? = null
    private var usbInterface: UsbInterface? = null
    private var epIn: UsbEndpoint? = null
    private var epOut: UsbEndpoint? = null
    private var readJob: Job? = null

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected

    private val _logs = MutableStateFlow<List<String>>(listOf("[USB] Connect ESP32/Arduino via OTG cable"))
    val logs: StateFlow<List<String>> = _logs

    private val _plotSamples = MutableStateFlow<List<Float>>(List(64) { 0f })
    val plotSamples: StateFlow<List<Float>> = _plotSamples

    private fun log(msg: String) {
        _logs.update { (it + msg).takeLast(120) }
    }

    fun listDevices(): List<UsbDevice> = usbManager.deviceList.values.toList()

    fun connectFirstAvailable(baudRate: Int, scope: CoroutineScope) {
        val device = usbManager.deviceList.values.firstOrNull()
        if (device == null) {
            log("[USB] No USB-OTG device detected")
            return
        }
        if (!usbManager.hasPermission(device)) {
            val pi = PendingIntent.getBroadcast(
                context,
                0,
                Intent("com.mechatools.app.USB_PERMISSION"),
                PendingIntent.FLAG_IMMUTABLE
            )
            usbManager.requestPermission(device, pi)
            log("[USB] Requested permission for VID=${device.vendorId} PID=${device.productId}. Tap Connect again after allowing.")
            return
        }

        val conn = usbManager.openDevice(device)
        if (conn == null) {
            log("[USB] Failed to open USB device")
            return
        }

        var foundIf: UsbInterface? = null
        var inEp: UsbEndpoint? = null
        var outEp: UsbEndpoint? = null

        for (i in 0 until device.interfaceCount) {
            val intf = device.getInterface(i)
            var tmpIn: UsbEndpoint? = null
            var tmpOut: UsbEndpoint? = null
            for (e in 0 until intf.endpointCount) {
                val ep = intf.getEndpoint(e)
                if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                    if (ep.direction == UsbConstants.USB_DIR_IN) tmpIn = ep else tmpOut = ep
                }
            }
            if (tmpIn != null && tmpOut != null) {
                foundIf = intf
                inEp = tmpIn
                outEp = tmpOut
                break
            }
        }

        if (foundIf == null || inEp == null || outEp == null) {
            conn.close()
            log("[USB] No bulk serial endpoints found on device")
            return
        }

        conn.claimInterface(foundIf, true)
        // Standard CDC-ACM SetLineCoding (115200 8N1)
        val lineCoding = byteArrayOf(
            (baudRate and 0xFF).toByte(),
            ((baudRate shr 8) and 0xFF).toByte(),
            ((baudRate shr 16) and 0xFF).toByte(),
            ((baudRate shr 24) and 0xFF).toByte(),
            0x00, 0x00, 0x08
        )
        conn.controlTransfer(0x21, 0x20, 0, 0, lineCoding, lineCoding.size, 1000)
        conn.controlTransfer(0x21, 0x22, 0x03, 0, null, 0, 1000) // DTR + RTS

        connection = conn
        usbInterface = foundIf
        epIn = inEp
        epOut = outEp
        _isConnected.value = true
        log("[USB] Connected (${device.productName ?: "Serial"}) @ $baudRate baud")

        readJob?.cancel()
        readJob = scope.launch(Dispatchers.IO) {
            val buf = ByteArray(256)
            val sb = StringBuilder()
            while (isActive && _isConnected.value) {
                val n = conn.bulkTransfer(inEp, buf, buf.size, 200)
                if (n > 0) {
                    sb.append(String(buf, 0, n, Charsets.UTF_8))
                    var nl = sb.indexOf("\n")
                    while (nl >= 0) {
                        val line = sb.substring(0, nl).trim()
                        sb.delete(0, nl + 1)
                        if (line.isNotEmpty()) {
                            log("RX> $line")
                            val num = Regex("[-+]?[0-9]*\\.?[0-9]+").find(line)?.value?.toFloatOrNull()
                            if (num != null) {
                                _plotSamples.update { (it + num).takeLast(64) }
                            }
                        }
                        nl = sb.indexOf("\n")
                    }
                }
            }
        }
    }

    fun send(text: String) {
        val conn = connection
        val out = epOut
        if (conn == null || out == null) {
            log("[TX-LOCAL] $text (not connected)")
            return
        }
        val bytes = "$text\r\n".toByteArray(Charsets.UTF_8)
        conn.bulkTransfer(out, bytes, bytes.size, 500)
        log("TX> $text")
    }

    fun disconnect() {
        readJob?.cancel()
        _isConnected.value = false
        usbInterface?.let { connection?.releaseInterface(it) }
        connection?.close()
        connection = null
        usbInterface = null
        epIn = null
        epOut = null
    }
}
