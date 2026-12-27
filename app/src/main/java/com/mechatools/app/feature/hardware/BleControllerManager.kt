package com.mechatools.app.feature.hardware

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

data class ScannedBleDevice(
    val name: String,
    val address: String,
    val rssi: Int,
    val device: BluetoothDevice
)

data class ConnectedBleNode(
    val name: String,
    val address: String,
    val gatt: BluetoothGatt,
    val txChar: BluetoothGattCharacteristic? = null
)

class BleControllerManager(private val context: Context) {
    private val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? get() = btManager?.adapter

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning

    private val _scannedDevices = MutableStateFlow<List<ScannedBleDevice>>(emptyList())
    val scannedDevices: StateFlow<List<ScannedBleDevice>> = _scannedDevices

    private val _connectedNodes = MutableStateFlow<Map<String, ConnectedBleNode>>(emptyMap())
    val connectedNodes: StateFlow<Map<String, ConnectedBleNode>> = _connectedNodes

    private val _telemetryLog = MutableStateFlow<List<String>>(listOf("[BLE] Ready (NimBLE Multi-Client supported)"))
    val telemetryLog: StateFlow<List<String>> = _telemetryLog

    private val cccdUuid = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    private fun log(msg: String) {
        _telemetryLog.update { (it + msg).takeLast(100) }
    }

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val dev = result.device ?: return
            val name = dev.name ?: result.scanRecord?.deviceName ?: "Unknown BLE"
            val item = ScannedBleDevice(name, dev.address, result.rssi, dev)
            _scannedDevices.update { list ->
                val idx = list.indexOfFirst { it.address == item.address }
                if (idx >= 0) list.toMutableList().apply { this[idx] = item }
                else (list + item).sortedByDescending { it.rssi }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun startScan() {
        val scanner = adapter?.bluetoothLeScanner
        if (scanner == null) {
            log("[ERR] Bluetooth adapter disabled or unavailable")
            return
        }
        _scannedDevices.value = emptyList()
        runCatching {
            scanner.startScan(scanCallback)
            _isScanning.value = true
            log("[SCAN] Scanning for ESP32 / NimBLE devices...")
        }.onFailure {
            log("[ERR] Scan failed: ${it.message}")
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        if (!_isScanning.value) return
        runCatching { adapter?.bluetoothLeScanner?.stopScan(scanCallback) }
        _isScanning.value = false
    }

    @SuppressLint("MissingPermission")
    fun connect(device: ScannedBleDevice) {
        if (_connectedNodes.value.containsKey(device.address)) return
        log("[CONN] Connecting to ${device.name} (${device.address})...")

        val gattCallback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    log("[OK] Connected: ${device.name}")
                    _connectedNodes.update { it + (device.address to ConnectedBleNode(device.name, device.address, gatt)) }
                    gatt.discoverServices()
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    log("[DISC] Disconnected: ${device.name}")
                    _connectedNodes.update { it - device.address }
                    gatt.close()
                }
            }

            override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                if (status != BluetoothGatt.GATT_SUCCESS) return
                var writableChar: BluetoothGattCharacteristic? = null
                gatt.services.forEach { svc ->
                    svc.characteristics.forEach { ch ->
                        val props = ch.properties
                        if (writableChar == null &&
                            ((props and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0 ||
                                (props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0)
                        ) {
                            writableChar = ch
                        }
                        if ((props and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) {
                            gatt.setCharacteristicNotification(ch, true)
                            val desc = ch.getDescriptor(cccdUuid)
                            if (desc != null) {
                                @Suppress("DEPRECATION")
                                desc.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                                @Suppress("DEPRECATION")
                                gatt.writeDescriptor(desc)
                            }
                        }
                    }
                }
                _connectedNodes.update { map ->
                    val existing = map[device.address] ?: return@update map
                    map + (device.address to existing.copy(txChar = writableChar))
                }
                log("[GATT] ${device.name}: TX=${writableChar?.uuid?.toString()?.take(8) ?: "none"}")
            }

            @Deprecated("Deprecated in API 33")
            override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
                @Suppress("DEPRECATION")
                val data = characteristic.value?.decodeToString()?.trim() ?: return
                log("[RX ${device.name}] $data")
            }

            override fun onCharacteristicChanged(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                value: ByteArray
            ) {
                log("[RX ${device.name}] ${value.decodeToString().trim()}")
            }
        }

        device.device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
    }

    @SuppressLint("MissingPermission")
    fun sendCommandToAll(command: String) {
        val nodes = _connectedNodes.value.values
        if (nodes.isEmpty()) {
            log("[TX-LOCAL] $command (no BLE device connected)")
            return
        }
        val payload = "$command\n".toByteArray(Charsets.UTF_8)
        nodes.forEach { node ->
            val ch = node.txChar
            if (ch != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    node.gatt.writeCharacteristic(ch, payload, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)
                } else {
                    @Suppress("DEPRECATION")
                    ch.value = payload
                    @Suppress("DEPRECATION")
                    node.gatt.writeCharacteristic(ch)
                }
                log("[TX ${node.name}] $command")
            } else {
                log("[WARN ${node.name}] No writable characteristic")
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnectAll() {
        stopScan()
        _connectedNodes.value.values.forEach {
            runCatching { it.gatt.disconnect(); it.gatt.close() }
        }
        _connectedNodes.value = emptyMap()
    }
}
