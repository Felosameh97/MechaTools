package com.mechatools.app.feature.sensors

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlin.coroutines.coroutineContext
import kotlin.math.*

data class Vec3Sample(
    val x: Float,
    val y: Float,
    val z: Float,
    val timestampNs: Long
) {
    val magnitude: Float get() = sqrt(x * x + y * y + z * z)
}

data class FftResult(
    val dominantHz: Double,
    val rpm: Double,
    val peakG: Double,
    val sampleRateHz: Double,
    val spectrum: List<Float>
)

object FftAnalyzer {
    /**
     * Radix-2 Cooley-Tukey FFT on a power-of-2 window (e.g., 256 samples).
     * Applies Hann window and removes DC offset before computing magnitude spectrum.
     */
    fun analyze(samples: FloatArray, sampleRateHz: Double): FftResult {
        val n = samples.size
        if (n < 16 || (n and (n - 1)) != 0 || sampleRateHz <= 0.0) {
            return FftResult(0.0, 0.0, 0.0, sampleRateHz, emptyList())
        }

        val mean = samples.average()
        val real = DoubleArray(n)
        val imag = DoubleArray(n)
        var peakG = 0.0

        for (i in 0 until n) {
            val centered = samples[i] - mean
            val g = abs(centered) / 9.80665
            if (g > peakG) peakG = g
            val hann = 0.5 * (1.0 - cos(2.0 * PI * i / (n - 1)))
            real[i] = centered * hann
            imag[i] = 0.0
        }

        // Bit-reversal permutation
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]; real[i] = real[j]; real[j] = tr
                val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
            }
        }

        // Butterfly stages
        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wLenR = cos(ang)
            val wLenI = sin(ang)
            var i = 0
            while (i < n) {
                var wR = 1.0
                var wI = 0.0
                for (k in 0 until len / 2) {
                    val uR = real[i + k]
                    val uI = imag[i + k]
                    val vR = real[i + k + len / 2] * wR - imag[i + k + len / 2] * wI
                    val vI = real[i + k + len / 2] * wI + imag[i + k + len / 2] * wR
                    real[i + k] = uR + vR
                    imag[i + k] = uI + vI
                    real[i + k + len / 2] = uR - vR
                    imag[i + k + len / 2] = uI - vI
                    val nextWR = wR * wLenR - wI * wLenI
                    wI = wR * wLenI + wI * wLenR
                    wR = nextWR
                }
                i += len
            }
            len = len shl 1
        }

        val half = n / 2
        val spectrum = ArrayList<Float>(half)
        var maxMag = 0.0
        var maxBin = 0

        // Skip bin 0 (DC) and bin 1 (very low drift)
        for (k in 0 until half) {
            val mag = hypot(real[k], imag[k]) / half
            spectrum.add(mag.toFloat())
            if (k >= 2 && mag > maxMag) {
                maxMag = mag
                maxBin = k
            }
        }

        val dominantHz = if (maxMag > 0.02) maxBin * sampleRateHz / n else 0.0
        val rpm = dominantHz * 60.0
        return FftResult(
            dominantHz = dominantHz,
            rpm = rpm,
            peakG = peakG,
            sampleRateHz = sampleRateHz,
            spectrum = spectrum
        )
    }
}

object SensorFlowProvider {
    fun vec3Flow(
        context: Context,
        sensorType: Int,
        samplingPeriodUs: Int = SensorManager.SENSOR_DELAY_GAME
    ): Flow<Vec3Sample> = callbackFlow {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = manager.getDefaultSensor(sensorType)
        if (sensor == null) {
            close()
            return@callbackFlow
        }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                trySend(
                    Vec3Sample(
                        x = event.values.getOrElse(0) { 0f },
                        y = event.values.getOrElse(1) { 0f },
                        z = event.values.getOrElse(2) { 0f },
                        timestampNs = event.timestamp
                    )
                )
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        manager.registerListener(listener, sensor, samplingPeriodUs)
        awaitClose { manager.unregisterListener(listener) }
    }

    fun scalarFlow(
        context: Context,
        sensorType: Int,
        samplingPeriodUs: Int = SensorManager.SENSOR_DELAY_UI
    ): Flow<Float> = callbackFlow {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = manager.getDefaultSensor(sensorType)
        if (sensor == null) {
            close()
            return@callbackFlow
        }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                trySend(event.values.getOrElse(0) { 0f })
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        manager.registerListener(listener, sensor, samplingPeriodUs)
        awaitClose { manager.unregisterListener(listener) }
    }
}

data class SoundSample(
    val dbSpl: Float,
    val peakAmp: Int
)

object AudioDecibelEngine {
    @SuppressLint("MissingPermission")
    fun soundFlow(): Flow<SoundSample> = flow {
        val sampleRate = 44100
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf
        )

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return@flow
        }

        val buffer = ShortArray(minBuf / 2)
        try {
            recorder.startRecording()
            while (coroutineContext.isActive) {
                val read = recorder.read(buffer, 0, buffer.size)
                if (read > 0) {
                    var sumSq = 0.0
                    var peak = 0
                    for (i in 0 until read) {
                        val v = buffer[i].toInt()
                        val av = abs(v)
                        if (av > peak) peak = av
                        sumSq += v.toDouble() * v.toDouble()
                    }
                    val rms = sqrt(sumSq / read).coerceAtLeast(1.0)
                    // Reference calibrated roughly to 90 dB full-scale
                    val db = (20.0 * log10(rms / 32767.0) + 94.0).coerceIn(20.0, 120.0)
                    emit(SoundSample(db.toFloat(), peak))
                }
            }
        } finally {
            runCatching { recorder.stop() }
            recorder.release()
        }
    }.flowOn(Dispatchers.IO)
}
