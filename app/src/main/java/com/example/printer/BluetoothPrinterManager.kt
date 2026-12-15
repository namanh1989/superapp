package com.example.printer

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.UUID

class BluetoothPrinterManager(private val context: Context) {

    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private val sendMutex = Mutex()

    private enum class ConnectMethod { SECURE, INSECURE, CHANNEL_1 }
    private val preferredMethodByMac = HashMap<String, ConnectMethod>()

    private var activeSocket: BluetoothSocket? = null
    private var activeAddress: String? = null

    private val _activeConnectedAddress = MutableStateFlow<String?>(null)
    val activeConnectedAddress: StateFlow<String?> = _activeConnectedAddress.asStateFlow()

    private val _devices = MutableStateFlow<List<BluetoothPrinterDeviceInfo>>(emptyList())
    val devices: StateFlow<List<BluetoothPrinterDeviceInfo>> = _devices.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _lastLog = MutableStateFlow("Chưa quét máy in Bluetooth")
    val lastLog: StateFlow<String> = _lastLog.asStateFlow()

    private val discoveredMap = LinkedHashMap<String, BluetoothPrinterDeviceInfo>()
    private var isRegistered = false

    private val btReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                BluetoothDevice.ACTION_FOUND -> {
                    if (!hasConnectPermission()) return
                    val dev = getBluetoothDeviceExtra(intent) ?: return
                    val addr = dev.address ?: return
                    val info = toDeviceInfo(dev)
                    discoveredMap[addr] = info
                    mergeAndPublish()
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    _isScanning.value = false
                    _lastLog.value = "Quét xong: tìm thấy ${_devices.value.size} thiết bị Bluetooth"
                }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    refreshPairedDevices()
                }
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    val dev = getBluetoothDeviceExtra(intent) ?: return
                    if (dev.address != null && dev.address == activeAddress) {
                        closeActiveSocketInternal()
                    }
                }
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    if (state != BluetoothAdapter.STATE_ON) {
                        closeActiveSocketInternal()
                    }
                    refreshPairedDevices()
                }
            }
        }
    }

    fun hasConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun hasScanPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_SCAN
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun requiredRuntimePermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            )
        } else {
            emptyArray()
        }
    }

    fun isBluetoothEnabled(): Boolean = adapter?.isEnabled == true

    fun register() {
        if (!isRegistered) {
            val filter = IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_FOUND)
                addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
                addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
                addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(btReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                context.registerReceiver(btReceiver, filter)
            }
            isRegistered = true
        }
        refreshPairedDevices()
    }

    fun unregister() {
        stopDiscovery()
        closeActiveSocketInternal()
        if (isRegistered) {
            runCatching { context.unregisterReceiver(btReceiver) }
            isRegistered = false
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshPairedDevices(): List<BluetoothPrinterDeviceInfo> {
        val bt = adapter ?: run {
            _lastLog.value = "Thiết bị không hỗ trợ Bluetooth"
            return emptyList()
        }
        if (!bt.isEnabled) {
            _lastLog.value = "Bluetooth đang tắt"
            _devices.value = emptyList()
            closeActiveSocketInternal()
            return emptyList()
        }
        if (!hasConnectPermission()) {
            _lastLog.value = "Cần cấp quyền Bluetooth để xem danh sách máy in"
            return emptyList()
        }

        val bonded = runCatching { bt.bondedDevices }.getOrNull().orEmpty()
        bonded.forEach { dev ->
            val addr = dev.address ?: return@forEach
            discoveredMap[addr] = toDeviceInfo(dev)
        }
        mergeAndPublish()
        _lastLog.value = if (_devices.value.isEmpty()) {
            "Chưa có máy in Bluetooth đã ghép nối"
        } else {
            "Có ${_devices.value.size} thiết bị Bluetooth"
        }
        return _devices.value
    }

    @SuppressLint("MissingPermission")
    fun startDiscovery() {
        val bt = adapter ?: return
        if (!bt.isEnabled) {
            _lastLog.value = "Vui lòng bật Bluetooth trên điện thoại trước."
            return
        }
        if (!hasConnectPermission() || !hasScanPermission()) {
            _lastLog.value = "Chưa có quyền tìm kiếm Bluetooth."
            return
        }
        refreshPairedDevices()
        if (bt.isDiscovering) {
            bt.cancelDiscovery()
        }
        val started = bt.startDiscovery()
        _isScanning.value = started
        _lastLog.value = if (started) "Đang tìm máy in Bluetooth xung quanh..." else "Không thể bắt đầu quét Bluetooth"
    }

    @SuppressLint("MissingPermission")
    fun stopDiscovery() {
        if (hasScanPermission()) {
            runCatching {
                if (adapter?.isDiscovering == true) adapter?.cancelDiscovery()
            }
        }
        _isScanning.value = false
    }

    @SuppressLint("MissingPermission")
    fun pairDevice(address: String) {
        if (!hasConnectPermission()) return
        val dev = runCatching { adapter?.getRemoteDevice(address) }.getOrNull() ?: return
        if (dev.bondState != BluetoothDevice.BOND_BONDED) {
            runCatching { dev.createBond() }
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun preConnect(address: String): Result<String> = withContext(Dispatchers.IO) {
        sendMutex.withLock {
            val bt = adapter
                ?: return@withLock Result.failure(IllegalStateException("Thiết bị không hỗ trợ Bluetooth."))
            if (!bt.isEnabled) {
                return@withLock Result.failure(IllegalStateException("Bluetooth đang tắt."))
            }
            if (!hasConnectPermission()) {
                return@withLock Result.failure(SecurityException("Chưa cấp quyền Bluetooth."))
            }
            if (address.isBlank()) {
                return@withLock Result.failure(IllegalStateException("Chưa chọn máy in Bluetooth."))
            }
            val existing = activeSocket
            if (existing != null && activeAddress == address && existing.isConnected) {
                val name = runCatching { existing.remoteDevice.name }.getOrNull() ?: address
                return@withLock Result.success(name)
            }
            if (hasScanPermission()) {
                runCatching { if (bt.isDiscovering) bt.cancelDiscovery() }
            }
            val device = runCatching { bt.getRemoteDevice(address) }.getOrNull()
                ?: return@withLock Result.failure(IllegalStateException("Không tìm thấy máy in ($address)."))
            return@withLock try {
                val socket = ensureConnectedSocketLocked(device, address)
                val name = runCatching { socket.remoteDevice.name }.getOrNull() ?: address
                _lastLog.value = "Đã giữ kết nối sẵn sàng với $name"
                Result.success(name)
            } catch (e: Exception) {
                closeActiveSocketInternal()
                _lastLog.value = "Không kết nối được $address: ${e.message}"
                Result.failure(
                    IllegalStateException("Không kết nối được máy in Bluetooth (${device.name ?: address}).")
                )
            }
        }
    }

    suspend fun disconnectActive() = withContext(Dispatchers.IO) {
        sendMutex.withLock {
            closeActiveSocketInternal()
            _lastLog.value = "Đã ngắt kết nối giữ sẵn Bluetooth"
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun sendRawBytes(address: String, bytes: ByteArray): Result<Int> =
        withContext(Dispatchers.IO) {
            sendMutex.withLock {
                val bt = adapter
                    ?: return@withLock Result.failure(IllegalStateException("Thiết bị không hỗ trợ Bluetooth."))
                if (!bt.isEnabled) {
                    closeActiveSocketInternal()
                    return@withLock Result.failure(IllegalStateException("Bluetooth đang tắt. Hãy bật Bluetooth để in."))
                }
                if (!hasConnectPermission()) {
                    return@withLock Result.failure(SecurityException("Chưa cấp quyền Bluetooth cho ứng dụng."))
                }
                if (address.isBlank()) {
                    return@withLock Result.failure(IllegalStateException("Chưa chọn máy in Bluetooth trong Cài đặt."))
                }

                if (hasScanPermission()) {
                    runCatching { if (bt.isDiscovering) bt.cancelDiscovery() }
                }

                val device = runCatching { bt.getRemoteDevice(address) }.getOrNull()
                    ?: return@withLock Result.failure(IllegalStateException("Không tìm thấy máy in Bluetooth ($address)."))

                val reused = activeAddress == address && activeSocket?.isConnected == true
                try {
                    val socket = ensureConnectedSocketLocked(device, address)
                    writePayload(socket, bytes)
                    val devName = runCatching { device.name }.getOrNull() ?: address
                    _lastLog.value = if (reused) {
                        "In nhanh (Keep-Alive) ${bytes.size} bytes → $devName"
                    } else {
                        "Bluetooth đã gửi ${bytes.size} bytes → $devName"
                    }
                    Result.success(bytes.size)
                } catch (firstErr: Exception) {
                    // If a previously kept-alive socket went stale, silently reconnect once and retry
                    closeActiveSocketInternal()
                    if (reused) {
                        try {
                            val freshSocket = ensureConnectedSocketLocked(device, address)
                            writePayload(freshSocket, bytes)
                            val devName = runCatching { device.name }.getOrNull() ?: address
                            _lastLog.value = "Đã tự kết nối lại và gửi ${bytes.size} bytes → $devName"
                            return@withLock Result.success(bytes.size)
                        } catch (retryErr: Exception) {
                            closeActiveSocketInternal()
                            _lastLog.value = "Lỗi in Bluetooth: ${retryErr.message}"
                        }
                    } else {
                        _lastLog.value = "Lỗi in Bluetooth: ${firstErr.message}"
                    }
                    Result.failure(
                        IllegalStateException(
                            "Không kết nối được máy in Bluetooth (${device.name ?: address}). Hãy kiểm tra máy in đã bật chưa."
                        )
                    )
                }
            }
        }

    private suspend fun writePayload(socket: BluetoothSocket, bytes: ByteArray) {
        val out = socket.outputStream
        val chunkSize = 4096
        var offset = 0
        var chunksSent = 0
        while (offset < bytes.size) {
            val len = minOf(chunkSize, bytes.size - offset)
            out.write(bytes, offset, len)
            offset += len
            chunksSent++
            if (offset < bytes.size && chunksSent % 4 == 0) {
                out.flush()
                delay(2)
            }
        }
        out.flush()
        delay(35)
    }

    @SuppressLint("MissingPermission")
    private fun ensureConnectedSocketLocked(device: BluetoothDevice, address: String): BluetoothSocket {
        val existing = activeSocket
        if (existing != null && activeAddress == address && existing.isConnected) {
            return existing
        }
        closeActiveSocketInternal()
        val socket = openSppSocket(device, address)
        activeSocket = socket
        activeAddress = address
        _activeConnectedAddress.value = address
        return socket
    }

    private fun closeActiveSocketInternal() {
        runCatching { activeSocket?.close() }
        activeSocket = null
        activeAddress = null
        _activeConnectedAddress.value = null
    }

    @SuppressLint("MissingPermission")
    private fun openSppSocket(device: BluetoothDevice, address: String): BluetoothSocket {
        val preferred = preferredMethodByMac[address]
        val order = buildList {
            if (preferred != null) add(preferred)
            ConnectMethod.entries.forEach { if (it != preferred) add(it) }
        }

        var lastError: Throwable? = null
        for (method in order) {
            var candidate: BluetoothSocket? = null
            try {
                candidate = when (method) {
                    ConnectMethod.SECURE -> device.createRfcommSocketToServiceRecord(SPP_UUID)
                    ConnectMethod.INSECURE -> device.createInsecureRfcommSocketToServiceRecord(SPP_UUID)
                    ConnectMethod.CHANNEL_1 -> {
                        val m = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
                        m.invoke(device, 1) as BluetoothSocket
                    }
                }
                candidate.connect()
                preferredMethodByMac[address] = method
                return candidate
            } catch (t: Throwable) {
                lastError = t
                runCatching { candidate?.close() }
            }
        }
        throw IOException(lastError?.message ?: "RFCOMM connect failed", lastError)
    }

    @SuppressLint("MissingPermission")
    private fun toDeviceInfo(dev: BluetoothDevice): BluetoothPrinterDeviceInfo {
        val name = runCatching { dev.name }.getOrNull().orEmpty()
        val majorClass = runCatching { dev.bluetoothClass?.majorDeviceClass }.getOrNull()
        val likely = majorClass == BluetoothClass.Device.Major.IMAGING ||
            name.contains("xp", ignoreCase = true) ||
            name.contains("printer", ignoreCase = true) ||
            name.contains("pos", ignoreCase = true) ||
            name.contains("mpt", ignoreCase = true) ||
            name.contains("mtp", ignoreCase = true) ||
            name.contains("pt-", ignoreCase = true) ||
            name.contains("rpp", ignoreCase = true)
        return BluetoothPrinterDeviceInfo(
            name = name,
            address = dev.address.orEmpty(),
            isBonded = dev.bondState == BluetoothDevice.BOND_BONDED,
            isLikelyPrinter = likely
        )
    }

    private fun mergeAndPublish() {
        _devices.value = discoveredMap.values.sortedWith(
            compareByDescending<BluetoothPrinterDeviceInfo> { it.isLikelyPrinter }
                .thenByDescending { it.isBonded }
                .thenBy { it.displayName }
        )
    }

    private fun getBluetoothDeviceExtra(intent: Intent): BluetoothDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
    }

    companion object {
        private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }
}
