package com.mechatools.app.feature.hardware

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL

object WifiHttpClient {
    suspend fun request(urlStr: String, method: String = "GET", body: String? = null): String =
        withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    requestMethod = method
                    connectTimeout = 4000
                    readTimeout = 4000
                    if (method == "POST" && body != null) {
                        doOutput = true
                        setRequestProperty("Content-Type", "application/json")
                        outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                    }
                }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val text = stream?.bufferedReader()?.readText().orEmpty()
                conn.disconnect()
                "HTTP $code: ${text.take(300)}"
            }.getOrElse { "ERR: ${it.message}" }
        }
}

/**
 * Lightweight pure-Kotlin MQTT 3.1.1 QoS 0 publisher over TCP Socket.
 */
object QuickMqttClient {
    suspend fun publish(
        host: String,
        port: Int,
        topic: String,
        payload: String,
        clientId: String = "MechaTools-${System.currentTimeMillis() % 10000}"
    ): String = withContext(Dispatchers.IO) {
        runCatching {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), 4000)
                val out: OutputStream = socket.getOutputStream()
                out.write(buildConnectPacket(clientId))
                out.flush()
                // Read CONNACK (4 bytes)
                val ack = ByteArray(4)
                socket.getInputStream().read(ack)
                if (ack[0].toInt() != 0x20 || ack[3].toInt() != 0x00) {
                    return@runCatching "MQTT CONNACK failed (rc=${ack[3].toInt()})"
                }
                out.write(buildPublishPacket(topic, payload))
                out.write(byteArrayOf(0xE0.toByte(), 0x00)) // DISCONNECT
                out.flush()
                "MQTT PUB OK -> $topic : $payload"
            }
        }.getOrElse { "MQTT ERR: ${it.message}" }
    }

    private fun encodeString(s: String): ByteArray {
        val bytes = s.toByteArray(Charsets.UTF_8)
        return byteArrayOf(((bytes.size shr 8) and 0xFF).toByte(), (bytes.size and 0xFF).toByte()) + bytes
    }

    private fun writeRemainingLength(out: ByteArrayOutputStream, len: Int) {
        var x = len
        do {
            var b = x % 128
            x /= 128
            if (x > 0) b = b or 0x80
            out.write(b)
        } while (x > 0)
    }

    private fun buildConnectPacket(clientId: String): ByteArray {
        val body = ByteArrayOutputStream().apply {
            write(encodeString("MQTT"))
            write(0x04) // Protocol level 3.1.1
            write(0x02) // Clean session
            write(0x00); write(0x3C) // KeepAlive 60s
            write(encodeString(clientId))
        }.toByteArray()

        return ByteArrayOutputStream().apply {
            write(0x10)
            writeRemainingLength(this, body.size)
            write(body)
        }.toByteArray()
    }

    private fun buildPublishPacket(topic: String, payload: String): ByteArray {
        val body = ByteArrayOutputStream().apply {
            write(encodeString(topic))
            write(payload.toByteArray(Charsets.UTF_8))
        }.toByteArray()

        return ByteArrayOutputStream().apply {
            write(0x30) // PUBLISH QoS 0
            writeRemainingLength(this, body.size)
            write(body)
        }.toByteArray()
    }
}
