package com.example.printer

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothSocket
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.io.OutputStream
import java.util.UUID

enum class PrinterTransport { CLASSIC, BLE }

enum class ConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED
}

data class DiscoveredPrinter(
    val name: String,
    val address: String,
    val isPaired: Boolean,
    val transport: PrinterTransport
)

data class PrinterState(
    val bluetoothSupported: Boolean = true,
    val bluetoothEnabled: Boolean = false,
    val hasPermissions: Boolean = false,
    val connectionStatus: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val connectedDevice: DiscoveredPrinter? = null,
    val discoveredDevices: List<DiscoveredPrinter> = emptyList(),
    val isScanning: Boolean = false,
    val lastError: String? = null
)

class BluetoothPrinterManager(private val context: Context) {
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? = bluetoothManager?.adapter

    private val _state = MutableStateFlow(
        PrinterState(
            bluetoothSupported = adapter != null,
            bluetoothEnabled = runCatching { adapter?.isEnabled == true }.getOrDefault(false),
            hasPermissions = checkPermissions()
        )
    )
    val state: StateFlow<PrinterState> = _state.asStateFlow()

    private var classicSocket: BluetoothSocket? = null
    private var classicOutput: OutputStream? = null

    private var bluetoothGatt: BluetoothGatt? = null
    private var bleWriteCharacteristic: BluetoothGattCharacteristic? = null
    private var bleReadyDeferred: CompletableDeferred<Boolean>? = null
    private var bleWriteDeferred: CompletableDeferred<Boolean>? = null

    private var discoveryReceiverRegistered = false
    private var bleScanCallback: ScanCallback? = null

    private val classicDiscoveryReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothDevice.ACTION_FOUND -> {
                    if (!checkPermissions()) return
                    val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    device?.let { d ->
                        val addr = d.address ?: return
                        val name = runCatching { d.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Bluetooth Device"
                        val isPaired = runCatching { d.bondState == BluetoothDevice.BOND_BONDED }.getOrDefault(false)
                        addOrUpdateDevice(DiscoveredPrinter(name, addr, isPaired, PrinterTransport.CLASSIC))
                    }
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    _state.update { it.copy(isScanning = false) }
                }
            }
        }
    }

    fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        }
    }

    fun checkPermissions(): Boolean {
        return requiredPermissions().all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun refreshStatus() {
        val enabled = runCatching { adapter?.isEnabled == true }.getOrDefault(false)
        val hasPerm = checkPermissions()
        _state.update {
            it.copy(
                bluetoothSupported = adapter != null,
                bluetoothEnabled = enabled,
                hasPermissions = hasPerm
            )
        }
        if (enabled && hasPerm) {
            loadPairedDevices()
        }
    }

    @SuppressLint("MissingPermission")
    fun loadPairedDevices() {
        val bt = adapter ?: return
        if (!checkPermissions()) return
        val paired = runCatching {
            bt.bondedDevices.orEmpty().map { d ->
                val name = d.name?.takeIf { it.isNotBlank() } ?: "Paired Printer"
                DiscoveredPrinter(name, d.address, true, PrinterTransport.CLASSIC)
            }
        }.getOrDefault(emptyList())
        _state.update { current ->
            val existingByAddr = current.discoveredDevices.associateBy { it.address }.toMutableMap()
            paired.forEach { existingByAddr[it.address] = it }
            current.copy(discoveredDevices = existingByAddr.values.sortedWith(compareByDescending<DiscoveredPrinter> { it.isPaired }.thenBy { it.name }))
        }
    }

    private fun addOrUpdateDevice(printer: DiscoveredPrinter) {
        _state.update { current ->
            val map = current.discoveredDevices.associateBy { it.address }.toMutableMap()
            val prev = map[printer.address]
            if (prev == null || (prev.name.startsWith("Bluetooth Device") && !printer.name.startsWith("Bluetooth Device"))) {
                map[printer.address] = printer.copy(isPaired = printer.isPaired || prev?.isPaired == true)
            }
            current.copy(
                discoveredDevices = map.values.sortedWith(compareByDescending<DiscoveredPrinter> { it.isPaired }.thenBy { it.name })
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun startScan() {
        refreshStatus()
        val bt = adapter
        if (bt == null) {
            _state.update { it.copy(lastError = "Bluetooth is not supported on this device.") }
            return
        }
        if (!checkPermissions()) {
            _state.update { it.copy(lastError = "Grant Bluetooth permissions to scan for printers.") }
            return
        }
        if (!bt.isEnabled) {
            _state.update { it.copy(lastError = "Turn on Bluetooth to discover thermal printers.") }
            return
        }

        stopScan()
        loadPairedDevices()
        _state.update { it.copy(isScanning = true, lastError = null) }

        // 1. Start Bluetooth Classic discovery
        runCatching {
            if (!discoveryReceiverRegistered) {
                val filter = IntentFilter().apply {
                    addAction(BluetoothDevice.ACTION_FOUND)
                    addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
                }
                ContextCompat.registerReceiver(context, classicDiscoveryReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
                discoveryReceiverRegistered = true
            }
            if (bt.isDiscovering) bt.cancelDiscovery()
            bt.startDiscovery()
        }

        // 2. Also start BLE scan for modern dual-mode / BLE thermal printers
        runCatching {
            val scanner = bt.bluetoothLeScanner ?: return@runCatching
            val cb = object : ScanCallback() {
                override fun onScanResult(callbackType: Int, result: ScanResult?) {
                    val d = result?.device ?: return
                    val addr = d.address ?: return
                    val name = d.name?.takeIf { it.isNotBlank() }
                        ?: result.scanRecord?.deviceName?.takeIf { it.isNotBlank() }
                        ?: return
                    addOrUpdateDevice(
                        DiscoveredPrinter(
                            name = name,
                            address = addr,
                            isPaired = d.bondState == BluetoothDevice.BOND_BONDED,
                            transport = PrinterTransport.BLE
                        )
                    )
                }
            }
            bleScanCallback = cb
            scanner.startScan(cb)
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        runCatching {
            if (checkPermissions() && adapter?.isDiscovering == true) {
                adapter.cancelDiscovery()
            }
        }
        runCatching {
            if (checkPermissions()) {
                bleScanCallback?.let { adapter?.bluetoothLeScanner?.stopScan(it) }
            }
            bleScanCallback = null
        }
        runCatching {
            if (discoveryReceiverRegistered) {
                context.unregisterReceiver(classicDiscoveryReceiver)
                discoveryReceiverRegistered = false
            }
        }
        _state.update { it.copy(isScanning = false) }
    }

    @SuppressLint("MissingPermission")
    suspend fun connect(printer: DiscoveredPrinter): Result<Unit> = withContext(Dispatchers.IO) {
        if (adapter == null) return@withContext Result.failure(IOException("Bluetooth not available on this device."))
        if (!checkPermissions()) return@withContext Result.failure(SecurityException("Bluetooth permission not granted."))
        if (!adapter.isEnabled) return@withContext Result.failure(IOException("Bluetooth is turned off."))

        stopScan()
        disconnect()
        _state.update { it.copy(connectionStatus = ConnectionStatus.CONNECTING, lastError = null) }

        val device = runCatching { adapter.getRemoteDevice(printer.address) }.getOrElse {
            _state.update { s -> s.copy(connectionStatus = ConnectionStatus.DISCONNECTED, lastError = "Invalid printer address.") }
            return@withContext Result.failure(it)
        }

        // Try chosen transport first, then fallback to alternate transport for dual-mode printers
        val primary = if (printer.transport == PrinterTransport.BLE) {
            connectBle(device, printer)
        } else {
            connectClassic(device, printer)
        }

        if (primary.isSuccess) return@withContext primary

        val fallback = if (printer.transport == PrinterTransport.BLE) {
            connectClassic(device, printer.copy(transport = PrinterTransport.CLASSIC))
        } else {
            connectBle(device, printer.copy(transport = PrinterTransport.BLE))
        }

        if (fallback.isFailure) {
            val msg = primary.exceptionOrNull()?.message ?: "Could not connect to ${printer.name}."
            _state.update {
                it.copy(
                    connectionStatus = ConnectionStatus.DISCONNECTED,
                    connectedDevice = null,
                    lastError = msg
                )
            }
        }
        fallback
    }

    @SuppressLint("MissingPermission")
    private fun connectClassic(device: BluetoothDevice, printer: DiscoveredPrinter): Result<Unit> {
        return try {
            val socket = try {
                device.createRfcommSocketToServiceRecord(SPP_UUID)
            } catch (_: Exception) {
                device.createInsecureRfcommSocketToServiceRecord(SPP_UUID)
            }
            socket.connect()
            classicSocket = socket
            classicOutput = socket.outputStream
            _state.update {
                it.copy(
                    connectionStatus = ConnectionStatus.CONNECTED,
                    connectedDevice = printer.copy(transport = PrinterTransport.CLASSIC),
                    lastError = null
                )
            }
            Result.success(Unit)
        } catch (e: IOException) {
            runCatching { classicSocket?.close() }
            classicSocket = null
            classicOutput = null
            // Common fallback for generic Chinese ESC/POS thermal printers using reflection channel 1
            try {
                val method = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
                val fallbackSocket = method.invoke(device, 1) as BluetoothSocket
                fallbackSocket.connect()
                classicSocket = fallbackSocket
                classicOutput = fallbackSocket.outputStream
                _state.update {
                    it.copy(
                        connectionStatus = ConnectionStatus.CONNECTED,
                        connectedDevice = printer.copy(transport = PrinterTransport.CLASSIC),
                        lastError = null
                    )
                }
                Result.success(Unit)
            } catch (_: Exception) {
                Result.failure(IOException("Unable to connect to ${printer.name}. Make sure it is powered on and paired."))
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun connectBle(device: BluetoothDevice, printer: DiscoveredPrinter): Result<Unit> {
        val ready = CompletableDeferred<Boolean>()
        bleReadyDeferred = ready
        val callback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                    gatt.discoverServices()
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    if (!ready.isCompleted) ready.complete(false)
                    _state.update {
                        it.copy(
                            connectionStatus = ConnectionStatus.DISCONNECTED,
                            connectedDevice = null
                        )
                    }
                }
            }

            override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    ready.complete(false)
                    return
                }
                val writable = findBleWriteCharacteristic(gatt)
                if (writable != null) {
                    bleWriteCharacteristic = writable
                    ready.complete(true)
                } else {
                    ready.complete(false)
                }
            }

            override fun onCharacteristicWrite(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                status: Int
            ) {
                bleWriteDeferred?.complete(status == BluetoothGatt.GATT_SUCCESS)
            }
        }

        bluetoothGatt = device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
        val ok = withTimeoutOrNull(8000L) { ready.await() } == true
        if (!ok) {
            runCatching { bluetoothGatt?.disconnect(); bluetoothGatt?.close() }
            bluetoothGatt = null
            bleWriteCharacteristic = null
            return Result.failure(IOException("BLE printer service not found on ${printer.name}."))
        }
        _state.update {
            it.copy(
                connectionStatus = ConnectionStatus.CONNECTED,
                connectedDevice = printer.copy(transport = PrinterTransport.BLE),
                lastError = null
            )
        }
        return Result.success(Unit)
    }

    private fun findBleWriteCharacteristic(gatt: BluetoothGatt): BluetoothGattCharacteristic? {
        val preferredUuids = listOf(
            UUID.fromString("49535343-fe7d-4ae5-8fa9-9fafd205e455"), // ISSC Transparent UART
            UUID.fromString("000018f0-0000-1000-8000-00805f9b34fb"), // Generic Thermal Printer
            UUID.fromString("6e400001-b5a3-f393-e0a9-e50e24dcca9e"), // Nordic UART
            UUID.fromString("0000ffe0-0000-1000-8000-00805f9b34fb"), // HM-10 / Cheap POS BLE
            UUID.fromString("0000ff00-0000-1000-8000-00805f9b34fb")
        )
        val sortedServices = gatt.services.sortedBy { svc ->
            val idx = preferredUuids.indexOf(svc.uuid)
            if (idx == -1) Int.MAX_VALUE else idx
        }
        for (service in sortedServices) {
            for (ch in service.characteristics) {
                val props = ch.properties
                if ((props and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0 ||
                    (props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
                ) {
                    return ch
                }
            }
        }
        return null
    }

    @SuppressLint("MissingPermission")
    suspend fun printBytes(bytes: ByteArray): Result<Unit> = withContext(Dispatchers.IO) {
        val current = _state.value
        if (current.connectionStatus != ConnectionStatus.CONNECTED || current.connectedDevice == null) {
            return@withContext Result.failure(IOException("No thermal printer connected."))
        }
        try {
            val out = classicOutput
            if (out != null && classicSocket?.isConnected == true) {
                out.write(bytes)
                out.flush()
                return@withContext Result.success(Unit)
            }

            val gatt = bluetoothGatt
            val ch = bleWriteCharacteristic
            if (gatt != null && ch != null) {
                val chunkSize = 20
                var offset = 0
                while (offset < bytes.size) {
                    val end = (offset + chunkSize).coerceAtMost(bytes.size)
                    val chunk = bytes.copyOfRange(offset, end)
                    val writeDone = CompletableDeferred<Boolean>()
                    bleWriteDeferred = writeDone
                    val writeType = if ((ch.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) {
                        BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                    } else {
                        BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                    }
                    val initiated = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        gatt.writeCharacteristic(ch, chunk, writeType) == BluetoothGatt.GATT_SUCCESS
                    } else {
                        @Suppress("DEPRECATION")
                        ch.value = chunk
                        ch.writeType = writeType
                        @Suppress("DEPRECATION")
                        gatt.writeCharacteristic(ch)
                    }
                    if (!initiated) throw IOException("Failed to send data chunk to BLE printer.")
                    if (writeType == BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT) {
                        withTimeoutOrNull(2000L) { writeDone.await() }
                    } else {
                        delay(18L)
                    }
                    offset = end
                }
                return@withContext Result.success(Unit)
            }

            disconnect()
            Result.failure(IOException("Printer connection was lost. Please reconnect."))
        } catch (e: IOException) {
            disconnect()
            val msg = "Printer disconnected during printing."
            _state.update { it.copy(lastError = msg) }
            Result.failure(IOException(msg, e))
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        runCatching { classicOutput?.close() }
        runCatching { classicSocket?.close() }
        classicOutput = null
        classicSocket = null
        runCatching { bluetoothGatt?.disconnect() }
        runCatching { bluetoothGatt?.close() }
        bluetoothGatt = null
        bleWriteCharacteristic = null
        _state.update {
            it.copy(
                connectionStatus = ConnectionStatus.DISCONNECTED,
                connectedDevice = null
            )
        }
    }

    fun clearError() {
        _state.update { it.copy(lastError = null) }
    }

    companion object {
        private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }
}
