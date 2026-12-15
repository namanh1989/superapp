package com.example.printer

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.os.Build
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.min

class UsbPrinterManager(private val context: Context) {

    private val usbManager: UsbManager? =
        context.getSystemService(Context.USB_SERVICE) as? UsbManager

    private val transferMutex = Mutex()

    private val _devices = MutableStateFlow<List<UsbPrinterDeviceInfo>>(emptyList())
    val devices: StateFlow<List<UsbPrinterDeviceInfo>> = _devices.asStateFlow()

    private val _selectedDeviceId = MutableStateFlow<Int?>(null)
    val selectedDeviceId: StateFlow<Int?> = _selectedDeviceId.asStateFlow()

    private val _lastLog = MutableStateFlow("Sẵn sàng quét máy in USB...")
    val lastLog: StateFlow<String> = _lastLog.asStateFlow()

    private var pendingPermissionDeferred: CompletableDeferred<Boolean>? = null
    private var pendingPermissionDeviceId: Int? = null

    // Active WebUSB-bridge session state
    private var bridgeConnection: UsbDeviceConnection? = null
    private var bridgeInterface: UsbInterface? = null
    private var bridgeDeviceId: Int? = null

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                ACTION_USB_PERMISSION -> {
                    val device = getUsbDeviceExtra(intent)
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    refreshDevices()
                    if (granted && device != null) {
                        _selectedDeviceId.value = device.deviceId
                        _lastLog.value = "Đã cấp quyền USB cho ${device.productName ?: device.deviceName}"
                    } else {
                        _lastLog.value = "Quyền truy cập USB bị từ chối."
                    }
                    if (device == null || pendingPermissionDeviceId == null || device.deviceId == pendingPermissionDeviceId) {
                        pendingPermissionDeferred?.complete(granted)
                        pendingPermissionDeferred = null
                        pendingPermissionDeviceId = null
                    }
                }
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    val device = getUsbDeviceExtra(intent)
                    refreshDevices()
                    if (device != null) {
                        _selectedDeviceId.value = device.deviceId
                        _lastLog.value = "Đã cắm thiết bị USB: ${device.productName ?: device.deviceName}"
                        if (usbManager?.hasPermission(device) == false && isLikelyThermalPrinter(device)) {
                            requestPermission(device.deviceId)
                        }
                    }
                }
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    val device = getUsbDeviceExtra(intent)
                    if (device != null && device.deviceId == bridgeDeviceId) {
                        closeBridgeSession()
                    }
                    refreshDevices()
                    if (device != null && device.deviceId == _selectedDeviceId.value) {
                        _selectedDeviceId.value = _devices.value.firstOrNull { it.isLikelyPrinter }?.deviceId
                            ?: _devices.value.firstOrNull()?.deviceId
                    }
                    _lastLog.value = "Đã rút cáp USB"
                }
            }
        }
    }

    private var isRegistered = false

    fun register() {
        if (!isRegistered) {
            val filter = IntentFilter().apply {
                addAction(ACTION_USB_PERMISSION)
                addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
                addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(usbReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                context.registerReceiver(usbReceiver, filter)
            }
            isRegistered = true
        }
        refreshDevices()
    }

    fun unregister() {
        closeBridgeSession()
        if (isRegistered) {
            runCatching { context.unregisterReceiver(usbReceiver) }
            isRegistered = false
        }
    }

    fun refreshDevices(): List<UsbPrinterDeviceInfo> {
        val manager = usbManager ?: return emptyList()
        val list = manager.deviceList.values.map { dev ->
            val bulkEndpointInfo = findBestPrinterInterface(dev)
            UsbPrinterDeviceInfo(
                deviceId = dev.deviceId,
                deviceName = dev.deviceName,
                productName = dev.productName.orEmpty(),
                manufacturerName = dev.manufacturerName.orEmpty(),
                vendorId = dev.vendorId,
                productId = dev.productId,
                hasPermission = manager.hasPermission(dev),
                isLikelyPrinter = isLikelyThermalPrinter(dev),
                interfaceClass = bulkEndpointInfo?.first?.interfaceClass ?: dev.deviceClass,
                hasBulkOut = bulkEndpointInfo != null
            )
        }.sortedWith(
            compareByDescending<UsbPrinterDeviceInfo> { it.isLikelyPrinter }
                .thenByDescending { it.hasPermission }
                .thenByDescending { it.hasBulkOut }
        )

        _devices.value = list
        val currentSelected = _selectedDeviceId.value
        if (currentSelected == null || list.none { it.deviceId == currentSelected }) {
            _selectedDeviceId.value = list.firstOrNull { it.isLikelyPrinter }?.deviceId
                ?: list.firstOrNull { it.hasBulkOut }?.deviceId
                ?: list.firstOrNull()?.deviceId
        }
        return list
    }

    fun selectDevice(deviceId: Int) {
        _selectedDeviceId.value = deviceId
        val dev = findRawDevice(deviceId)
        if (dev != null && usbManager?.hasPermission(dev) == false) {
            requestPermission(deviceId)
        }
    }

    fun requestPermission(deviceId: Int) {
        val manager = usbManager ?: return
        val device = findRawDevice(deviceId) ?: return
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val intent = Intent(ACTION_USB_PERMISSION).setPackage(context.packageName)
        val pendingIntent = PendingIntent.getBroadcast(context, deviceId, intent, flags)
        manager.requestPermission(device, pendingIntent)
    }

    suspend fun requestPermissionSuspend(deviceId: Int): Boolean {
        val manager = usbManager ?: return false
        val device = findRawDevice(deviceId) ?: return false
        if (manager.hasPermission(device)) return true

        val deferred = CompletableDeferred<Boolean>()
        pendingPermissionDeferred = deferred
        pendingPermissionDeviceId = deviceId
        requestPermission(deviceId)

        return withTimeoutOrNull(25_000L) { deferred.await() } ?: false
    }

    suspend fun sendRawBytes(bytes: ByteArray, targetDeviceId: Int? = null): Result<Int> =
        withContext(Dispatchers.IO) {
            transferMutex.withLock {
                val manager = usbManager
                    ?: return@withLock Result.failure(IllegalStateException("Thiết bị không hỗ trợ USB Host."))

                refreshDevices()
                val deviceId = targetDeviceId ?: _selectedDeviceId.value
                    ?: return@withLock Result.failure(IllegalStateException("Chưa phát hiện máy in Xprinter qua cổng USB."))

                val device = findRawDevice(deviceId)
                    ?: return@withLock Result.failure(IllegalStateException("Không tìm thấy máy in USB đã chọn."))

                if (!manager.hasPermission(device)) {
                    return@withLock Result.failure(SecurityException("Chưa có quyền USB. Vui lòng bấm Kết nối USB để cấp quyền."))
                }

                val pair = findBestPrinterInterface(device)
                    ?: return@withLock Result.failure(IllegalStateException("Thiết bị USB này không có cổng Bulk OUT để nhận lệnh in."))

                val (usbInterface, outEndpoint) = pair
                val connection = manager.openDevice(device)
                    ?: return@withLock Result.failure(IllegalStateException("Không thể mở kết nối tới máy in USB."))

                try {
                    if (!connection.claimInterface(usbInterface, true)) {
                        return@withLock Result.failure(IllegalStateException("Không thể chiếm quyền giao diện USB (claimInterface)."))
                    }
                    val totalSent = writeChunked(connection, outEndpoint, bytes)
                    _lastLog.value = "Đã gửi $totalSent bytes tới ${device.productName ?: "Xprinter"}"
                    Result.success(totalSent)
                } catch (e: Exception) {
                    _lastLog.value = "Lỗi gửi dữ liệu USB: ${e.message}"
                    Result.failure(e)
                } finally {
                    runCatching { connection.releaseInterface(usbInterface) }
                    runCatching { connection.close() }
                }
            }
        }

    // --- WebUSB Polyfill Support Methods ---

    fun openBridgeSession(deviceId: Int): Boolean {
        val manager = usbManager ?: return false
        val device = findRawDevice(deviceId) ?: return false
        if (!manager.hasPermission(device)) return false

        if (bridgeDeviceId == deviceId && bridgeConnection != null) {
            return true
        }
        closeBridgeSession()
        val conn = manager.openDevice(device) ?: return false
        bridgeConnection = conn
        bridgeDeviceId = deviceId
        return true
    }

    fun claimBridgeInterface(deviceId: Int, interfaceNumber: Int): Boolean {
        val device = findRawDevice(deviceId) ?: return false
        val conn = if (bridgeDeviceId == deviceId && bridgeConnection != null) {
            bridgeConnection
        } else {
            if (!openBridgeSession(deviceId)) return false
            bridgeConnection
        } ?: return false

        val targetIntf = (0 until device.interfaceCount)
            .map { device.getInterface(it) }
            .firstOrNull { it.id == interfaceNumber }
            ?: findBestPrinterInterface(device)?.first
            ?: return false

        val ok = conn.claimInterface(targetIntf, true)
        if (ok) {
            bridgeInterface = targetIntf
        }
        return ok
    }

    fun transferOutBridge(deviceId: Int, endpointNumber: Int, data: ByteArray): Result<Int> {
        val device = findRawDevice(deviceId)
            ?: return Result.failure(IllegalStateException("USB device not found"))
        val conn = bridgeConnection
            ?: return Result.failure(IllegalStateException("USB device is not opened"))

        val activeIntf = bridgeInterface ?: findBestPrinterInterface(device)?.first
            ?: return Result.failure(IllegalStateException("No USB interface claimed"))

        val endpoint = (0 until activeIntf.endpointCount)
            .map { activeIntf.getEndpoint(it) }
            .firstOrNull {
                it.direction == UsbConstants.USB_DIR_OUT &&
                    (endpointNumber <= 0 || it.endpointNumber == endpointNumber)
            }
            ?: findBestPrinterInterface(device)?.second
            ?: return Result.failure(IllegalStateException("No Bulk OUT endpoint"))

        return try {
            val sent = writeChunked(conn, endpoint, data)
            _lastLog.value = "WebUSB đã gửi $sent bytes"
            Result.success(sent)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun closeBridgeSession() {
        runCatching {
            val intf = bridgeInterface
            if (intf != null) bridgeConnection?.releaseInterface(intf)
        }
        runCatching { bridgeConnection?.close() }
        bridgeInterface = null
        bridgeConnection = null
        bridgeDeviceId = null
    }

    fun describeDeviceForWebUsb(info: UsbPrinterDeviceInfo): WebUsbDeviceDescriptor {
        val raw = findRawDevice(info.deviceId)
        val bestPair = raw?.let { findBestPrinterInterface(it) }
        val intfNumber = bestPair?.first?.id ?: 0
        val outEpNumber = bestPair?.second?.endpointNumber ?: 1
        return WebUsbDeviceDescriptor(
            deviceId = info.deviceId,
            vendorId = info.vendorId,
            productId = info.productId,
            productName = info.displayName,
            manufacturerName = info.manufacturerName.ifBlank { "Xprinter" },
            serialNumber = raw?.let {
                runCatching { if (info.hasPermission) it.serialNumber else "" }.getOrNull()
            }.orEmpty(),
            interfaceNumber = intfNumber,
            endpointOutNumber = outEpNumber
        )
    }

    private fun writeChunked(
        connection: UsbDeviceConnection,
        endpoint: UsbEndpoint,
        data: ByteArray
    ): Int {
        val chunkSize = min(16384, (endpoint.maxPacketSize.coerceAtLeast(64)) * 64)
        var offset = 0
        while (offset < data.size) {
            val len = min(chunkSize, data.size - offset)
            val slice = if (offset == 0 && len == data.size) {
                data
            } else {
                data.copyOfRange(offset, offset + len)
            }
            val transferred = connection.bulkTransfer(endpoint, slice, len, 6000)
            if (transferred < 0) {
                throw IllegalStateException("bulkTransfer thất bại tại byte $offset/${data.size} (code=$transferred)")
            }
            offset += transferred
            if (transferred == 0) {
                throw IllegalStateException("Máy in không phản hồi (0 bytes transferred)")
            }
        }
        return offset
    }

    private fun findRawDevice(deviceId: Int): UsbDevice? =
        usbManager?.deviceList?.values?.firstOrNull { it.deviceId == deviceId }

    private fun findBestPrinterInterface(device: UsbDevice): Pair<UsbInterface, UsbEndpoint>? {
        val candidates = mutableListOf<Pair<UsbInterface, UsbEndpoint>>()
        for (i in 0 until device.interfaceCount) {
            val intf = device.getInterface(i)
            for (j in 0 until intf.endpointCount) {
                val ep = intf.getEndpoint(j)
                if (ep.direction == UsbConstants.USB_DIR_OUT &&
                    ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK
                ) {
                    candidates.add(intf to ep)
                }
            }
        }
        return candidates.firstOrNull { it.first.interfaceClass == UsbConstants.USB_CLASS_PRINTER }
            ?: candidates.firstOrNull { it.first.interfaceClass == UsbConstants.USB_CLASS_VENDOR_SPEC }
            ?: candidates.firstOrNull()
    }

    private fun isLikelyThermalPrinter(device: UsbDevice): Boolean {
        if (device.deviceClass == UsbConstants.USB_CLASS_PRINTER) return true
        for (i in 0 until device.interfaceCount) {
            if (device.getInterface(i).interfaceClass == UsbConstants.USB_CLASS_PRINTER) {
                return true
            }
        }
        return device.vendorId in KNOWN_PRINTER_VIDS ||
            device.productName.orEmpty().contains("printer", ignoreCase = true) ||
            device.productName.orEmpty().contains("xprinter", ignoreCase = true) ||
            device.manufacturerName.orEmpty().contains("xprinter", ignoreCase = true)
    }

    private fun getUsbDeviceExtra(intent: Intent): UsbDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
        }
    }

    data class WebUsbDeviceDescriptor(
        val deviceId: Int,
        val vendorId: Int,
        val productId: Int,
        val productName: String,
        val manufacturerName: String,
        val serialNumber: String,
        val interfaceNumber: Int,
        val endpointOutNumber: Int
    )

    companion object {
        private const val ACTION_USB_PERMISSION = "com.aistudio.xprintlabel.USB_PERMISSION"
        private val KNOWN_PRINTER_VIDS = setOf(
            0x0483, // STMicroelectronics (Xprinter XP-420B / XP-350B / XP-365B)
            0x1FC9, // NXP
            0x0416, // Winbond / Nuvoton
            0x0FE6, // Xprinter / ICS
            0x2D84, // Xprinter
            0x6868, // Thermal Printer
            0x1A86, // CH340 USB-Serial
            0x0525, // Netchip
            0x1504, // Bixolon / Thermal
            0x04B8, // Epson
            0x0DD4  // Custom
        )
    }
}
