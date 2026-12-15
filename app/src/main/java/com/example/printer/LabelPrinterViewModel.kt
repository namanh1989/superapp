package com.example.printer

import android.app.Application
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class WebBrowserUiState(
    val currentUrl: String = PrinterSettings.DEFAULT_WEB_URL,
    val pageTitle: String = "SuperApp",
    val progress: Int = 0,
    val isLoading: Boolean = true,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val errorMessage: String? = null
)

data class PrintPreviewUiState(
    val showPreviewSheet: Boolean = false,
    val sourceBitmap: Bitmap? = null,
    val monochromePreview: Bitmap? = null,
    val isPreparingPreview: Boolean = false,
    val isPrinting: Boolean = false,
    val copies: Int = 1
)

data class UpdateUiState(
    val isChecking: Boolean = false,
    val releaseInfo: GitHubReleaseInfo? = null,
    val showUpdateDialog: Boolean = false,
    val statusMessage: String? = null
)

class LabelPrinterViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepo = PrinterSettingsRepository(application.applicationContext)
    val usbPrinterManager = UsbPrinterManager(application.applicationContext)
    val bluetoothPrinterManager = BluetoothPrinterManager(application.applicationContext)

    val settings: StateFlow<PrinterSettings> = settingsRepo.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = PrinterSettings()
    )

    val usbDevices: StateFlow<List<UsbPrinterDeviceInfo>> = usbPrinterManager.devices
    val selectedUsbDeviceId: StateFlow<Int?> = usbPrinterManager.selectedDeviceId
    val usbLog: StateFlow<String> = usbPrinterManager.lastLog

    val bluetoothDevices: StateFlow<List<BluetoothPrinterDeviceInfo>> = bluetoothPrinterManager.devices
    val isScanningBluetooth: StateFlow<Boolean> = bluetoothPrinterManager.isScanning
    val bluetoothLog: StateFlow<String> = bluetoothPrinterManager.lastLog
    val activeBluetoothAddress: StateFlow<String?> = bluetoothPrinterManager.activeConnectedAddress

    private val _isConnectingBluetooth = MutableStateFlow(false)
    val isConnectingBluetooth: StateFlow<Boolean> = _isConnectingBluetooth.asStateFlow()

    private val _webState = MutableStateFlow(WebBrowserUiState())
    val webState: StateFlow<WebBrowserUiState> = _webState.asStateFlow()

    private val _previewState = MutableStateFlow(PrintPreviewUiState())
    val previewState: StateFlow<PrintPreviewUiState> = _previewState.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _updateState = MutableStateFlow(UpdateUiState())
    val updateState: StateFlow<UpdateUiState> = _updateState.asStateFlow()

    private var webViewRef: WebView? = null

    val bridge = WebPrintBridge(
        context = application.applicationContext,
        usbPrinterManager = usbPrinterManager,
        settingsProvider = { settings.value },
        scope = viewModelScope,
        webViewProvider = { webViewRef },
        onRequestPrintCurrentPage = { handlePrimaryPrintAction() },
        onPrintBitmapRequested = { bmp -> handleIncomingBitmapForPrint(bmp) },
        onPrintStatusMessage = { msg -> showMessage(msg) }
    )

    init {
        viewModelScope.launch(Dispatchers.Default) {
            usbPrinterManager.register()
            bluetoothPrinterManager.register()
        }

        viewModelScope.launch {
            settings.collect { s ->
                if (_previewState.value.showPreviewSheet && _previewState.value.sourceBitmap != null) {
                    regenerateMonochromePreview(_previewState.value.sourceBitmap!!, s)
                }
            }
        }
        viewModelScope.launch {
            settingsRepo.ensureDefaultSumsThemeApplied()
            val saved = settingsRepo.settings.first()
            if (saved.savedBluetoothAddress.isNotBlank() &&
                saved.transportMode != TransportMode.USB &&
                bluetoothPrinterManager.isBluetoothEnabled() &&
                bluetoothPrinterManager.hasConnectPermission()
            ) {
                launch(Dispatchers.IO) {
                    bluetoothPrinterManager.preConnect(saved.savedBluetoothAddress)
                }
            }
            if (saved.autoCheckUpdates && saved.githubRepo.isNotBlank()) {
                checkForUpdates(repoOverride = saved.githubRepo, manual = false)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        flushWebSession()
        usbPrinterManager.unregister()
        bluetoothPrinterManager.unregister()
    }

    fun flushWebSession() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { CookieManager.getInstance().flush() }
        }
    }

    fun refreshPrintersAsync() {
        viewModelScope.launch(Dispatchers.IO) {
            usbPrinterManager.refreshDevices()
            bluetoothPrinterManager.refreshPairedDevices()
        }
    }

    fun attachWebView(webView: WebView) {
        webViewRef = webView
    }

    fun updateWebUrlState(url: String) {
        _webState.update { it.copy(currentUrl = url) }
    }

    fun updateWebTitle(title: String) {
        _webState.update { it.copy(pageTitle = title) }
    }

    fun updateWebProgress(progress: Int) {
        _webState.update { it.copy(progress = progress) }
    }

    fun updateWebLoading(loading: Boolean) {
        _webState.update { it.copy(isLoading = loading) }
    }

    fun updateNavigationState(canGoBack: Boolean, canGoForward: Boolean) {
        _webState.update { it.copy(canGoBack = canGoBack, canGoForward = canGoForward) }
    }

    fun updateWebError(error: String?) {
        _webState.update { it.copy(errorMessage = error) }
    }

    fun navigateToUrl(rawInput: String, saveAsDefault: Boolean = false) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return
        val normalized = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        webViewRef?.loadUrl(normalized)
        _webState.update { it.copy(currentUrl = normalized, errorMessage = null) }
        if (saveAsDefault) {
            viewModelScope.launch {
                settingsRepo.updateSettings { it.copy(webUrl = normalized) }
            }
        }
    }

    fun reloadWeb() {
        webViewRef?.reload()
    }

    fun goHomeWeb() {
        val homeUrl = settings.value.webUrl.ifBlank { PrinterSettings.DEFAULT_WEB_URL }
        webViewRef?.loadUrl(homeUrl)
    }

    fun goBackWeb(): Boolean {
        val wv = webViewRef ?: return false
        return if (wv.canGoBack()) {
            wv.goBack()
            true
        } else {
            false
        }
    }

    fun handlePrimaryPrintAction() {
        val wv = webViewRef
        if (wv == null) {
            showMessage("Trang web chưa tải xong.")
            return
        }
        val bmp = captureWebViewVisibleBitmap(wv)
        if (bmp == null) {
            showMessage("Không chụp được nội dung nhãn trên màn hình.")
            return
        }
        handleIncomingBitmapForPrint(bmp)
    }

    private fun handleIncomingBitmapForPrint(bitmap: Bitmap) {
        val currentSettings = settings.value
        if (currentSettings.instantPrintNoPreview && hasReadyPrinter(currentSettings)) {
            printBitmapDirectly(bitmap, currentSettings)
        } else {
            openPreviewWithBitmap(bitmap)
        }
    }

    private fun printBitmapDirectly(source: Bitmap, currentSettings: PrinterSettings) {
        viewModelScope.launch {
            _previewState.update { it.copy(isPrinting = true) }
            val payload = withContext(Dispatchers.Default) {
                val mono = ThermalImageEncoder.prepareMonochromeBitmap(
                    source = source,
                    targetWidthPx = currentSettings.labelPreset.widthPx,
                    targetHeightPx = currentSettings.labelPreset.heightPx,
                    threshold = currentSettings.threshold,
                    ditherMode = currentSettings.ditherMode,
                    autoTrim = currentSettings.autoTrimWhitespace
                )
                encodeThermalPayload(mono, currentSettings, currentSettings.defaultCopies)
            }
            val result = sendToActivePrinter(payload, currentSettings)
            _previewState.update { it.copy(isPrinting = false) }
            result.fold(
                onSuccess = { via -> showMessage("Đã gửi lệnh in qua $via") },
                onFailure = { err -> showMessage(err.message ?: "Không thể gửi lệnh in.") }
            )
        }
    }

    fun openPreviewWithBitmap(bitmap: Bitmap) {
        val currentSettings = settings.value
        _previewState.update {
            it.copy(
                showPreviewSheet = true,
                sourceBitmap = bitmap,
                copies = currentSettings.defaultCopies,
                isPreparingPreview = true
            )
        }
        regenerateMonochromePreview(bitmap, currentSettings)
    }

    private fun regenerateMonochromePreview(source: Bitmap, currentSettings: PrinterSettings) {
        viewModelScope.launch(Dispatchers.Default) {
            val bw = ThermalImageEncoder.prepareMonochromeBitmap(
                source = source,
                targetWidthPx = currentSettings.labelPreset.widthPx,
                targetHeightPx = currentSettings.labelPreset.heightPx,
                threshold = currentSettings.threshold,
                ditherMode = currentSettings.ditherMode,
                autoTrim = currentSettings.autoTrimWhitespace
            )
            _previewState.update {
                it.copy(monochromePreview = bw, isPreparingPreview = false)
            }
        }
    }

    fun updatePreviewCopies(delta: Int) {
        _previewState.update {
            it.copy(copies = (it.copies + delta).coerceIn(1, 50))
        }
    }

    fun dismissPreview() {
        _previewState.update { it.copy(showPreviewSheet = false) }
    }

    fun printCurrentPreview() {
        val preview = _previewState.value.monochromePreview
        if (preview == null) {
            showMessage("Bản xem trước chưa sẵn sàng.")
            return
        }
        val currentSettings = settings.value
        val copies = _previewState.value.copies

        viewModelScope.launch {
            _previewState.update { it.copy(isPrinting = true) }
            val payload = withContext(Dispatchers.Default) {
                encodeThermalPayload(preview, currentSettings, copies)
            }

            val result = sendToActivePrinter(payload, currentSettings)
            _previewState.update { it.copy(isPrinting = false) }

            result.fold(
                onSuccess = { via ->
                    showMessage("Đã in $copies nhãn qua $via")
                    _previewState.update { it.copy(showPreviewSheet = false) }
                },
                onFailure = { err ->
                    showMessage(err.message ?: "Không thể gửi lệnh in.")
                }
            )
        }
    }

    fun printTestPage() {
        val currentSettings = settings.value
        val activeUsb = usbDevices.value.firstOrNull { it.deviceId == selectedUsbDeviceId.value }
        val printerName = when {
            activeUsb != null && activeUsb.hasPermission -> activeUsb.displayName
            currentSettings.savedBluetoothName.isNotBlank() -> currentSettings.savedBluetoothName
            else -> "Xprinter"
        }

        viewModelScope.launch {
            val payload = withContext(Dispatchers.Default) {
                when (currentSettings.protocol) {
                    PrinterProtocol.TSPL -> ThermalImageEncoder.buildTestTsplLabel(
                        preset = currentSettings.labelPreset,
                        printerName = printerName
                    )
                    PrinterProtocol.ESC_POS -> ThermalImageEncoder.buildTestEscPosReceipt(
                        printerName = printerName,
                        autoCut = currentSettings.autoCutEscPos
                    )
                }
            }
            val result = sendToActivePrinter(payload, currentSettings)
            result.fold(
                onSuccess = { via -> showMessage("Đã in thử qua $via") },
                onFailure = { err -> showMessage(err.message ?: "In thử thất bại.") }
            )
        }
    }

    fun selectBluetoothPrinter(device: BluetoothPrinterDeviceInfo) {
        if (!device.isBonded) {
            bluetoothPrinterManager.pairDevice(device.address)
            showMessage("Đang ghép nối với ${device.displayName}...")
        }
        updateSettings {
            it.copy(
                savedBluetoothAddress = device.address,
                savedBluetoothName = device.displayName,
                transportMode = if (it.transportMode == TransportMode.USB) TransportMode.AUTO else it.transportMode
            )
        }
        if (device.isBonded) {
            preConnectBluetooth(device.address, silent = true)
        }
    }

    fun preConnectBluetooth(address: String = settings.value.savedBluetoothAddress, silent: Boolean = false) {
        if (address.isBlank()) return
        viewModelScope.launch {
            _isConnectingBluetooth.value = true
            val res = bluetoothPrinterManager.preConnect(address)
            _isConnectingBluetooth.value = false
            if (!silent) {
                res.fold(
                    onSuccess = { name -> showMessage("Đã giữ kết nối siêu tốc với $name") },
                    onFailure = { err -> showMessage(err.message ?: "Không kết nối được Bluetooth.") }
                )
            }
        }
    }

    fun disconnectBluetooth() {
        viewModelScope.launch {
            bluetoothPrinterManager.disconnectActive()
            showMessage("Đã ngắt giữ kết nối Bluetooth")
        }
    }

    fun hasReadyPrinter(s: PrinterSettings = settings.value): Boolean {
        val usbReady = usbDevices.value.any { it.deviceId == selectedUsbDeviceId.value && it.hasPermission }
        val btReady = s.savedBluetoothAddress.isNotBlank() && bluetoothPrinterManager.isBluetoothEnabled()
        return when (s.transportMode) {
            TransportMode.USB -> usbReady
            TransportMode.BLUETOOTH -> btReady
            TransportMode.AUTO -> usbReady || btReady
        }
    }

    fun activePrinterSummary(s: PrinterSettings = settings.value): Pair<String, Boolean> {
        val usbDev = usbDevices.value.firstOrNull { it.deviceId == selectedUsbDeviceId.value }
        val usbReady = usbDev != null && usbDev.hasPermission
        val btReady = s.savedBluetoothAddress.isNotBlank() && bluetoothPrinterManager.isBluetoothEnabled()
        val btKeepAlive = btReady && activeBluetoothAddress.value == s.savedBluetoothAddress
        return when (s.transportMode) {
            TransportMode.USB -> {
                if (usbReady) "USB · ${usbDev!!.displayName}" to true
                else if (usbDev != null) "USB · Cần cấp quyền" to false
                else "USB · Chưa cắm cáp" to false
            }
            TransportMode.BLUETOOTH -> {
                val btName = s.savedBluetoothName.ifBlank { s.savedBluetoothAddress }
                when {
                    btKeepAlive -> "BT Siêu tốc · $btName" to true
                    btReady -> "BT · $btName" to true
                    s.savedBluetoothAddress.isNotBlank() -> "BT · Bật Bluetooth" to false
                    else -> "BT · Chưa chọn máy in" to false
                }
            }
            TransportMode.AUTO -> {
                val btName = s.savedBluetoothName.ifBlank { s.savedBluetoothAddress }
                when {
                    usbReady -> "USB · ${usbDev!!.displayName}" to true
                    btKeepAlive -> "BT Siêu tốc · $btName" to true
                    btReady -> "BT · $btName" to true
                    usbDev != null -> "USB · Cần cấp quyền" to false
                    else -> "Chưa kết nối USB / BT" to false
                }
            }
        }
    }

    private suspend fun sendToActivePrinter(
        payload: ByteArray,
        currentSettings: PrinterSettings
    ): Result<String> {
        val usbDev = usbDevices.value.firstOrNull { it.deviceId == selectedUsbDeviceId.value }
        val usbReady = usbDev != null && usbDev.hasPermission
        val btAddr = currentSettings.savedBluetoothAddress

        return when (currentSettings.transportMode) {
            TransportMode.USB -> {
                usbPrinterManager.sendRawBytes(payload).map { "USB (${it / 1024} KB)" }
            }
            TransportMode.BLUETOOTH -> {
                bluetoothPrinterManager.sendRawBytes(btAddr, payload)
                    .map { "Bluetooth (${currentSettings.savedBluetoothName.ifBlank { btAddr }})" }
            }
            TransportMode.AUTO -> {
                when {
                    usbReady -> usbPrinterManager.sendRawBytes(payload).map { "USB (${it / 1024} KB)" }
                    btAddr.isNotBlank() -> bluetoothPrinterManager.sendRawBytes(btAddr, payload)
                        .map { "Bluetooth (${currentSettings.savedBluetoothName.ifBlank { btAddr }})" }
                    usbDev != null -> {
                        usbPrinterManager.requestPermission(usbDev.deviceId)
                        Result.failure(SecurityException("Vui lòng bấm OK để cấp quyền USB cho ${usbDev.displayName}."))
                    }
                    else -> Result.failure(
                        IllegalStateException("Chưa kết nối máy in. Mở Cài đặt để cắm USB hoặc chọn máy in Bluetooth.")
                    )
                }
            }
        }
    }

    private fun encodeThermalPayload(
        monoBitmap: Bitmap,
        currentSettings: PrinterSettings,
        copies: Int
    ): ByteArray {
        return when (currentSettings.protocol) {
            PrinterProtocol.TSPL -> ThermalImageEncoder.encodeTsplBitmapCommand(
                monochromeBitmap = monoBitmap,
                widthMm = currentSettings.labelPreset.widthMm,
                heightMm = currentSettings.labelPreset.heightMm,
                gapMm = currentSettings.labelPreset.gapMm,
                density = currentSettings.density,
                speed = currentSettings.speed,
                copies = copies,
                invertBits = currentSettings.invertTsplBits
            )
            PrinterProtocol.ESC_POS -> ThermalImageEncoder.encodeEscPosRasterCommand(
                monochromeBitmap = monoBitmap,
                autoCut = currentSettings.autoCutEscPos,
                copies = copies
            )
        }
    }

    fun checkForUpdates(repoOverride: String? = null, manual: Boolean = true) {
        val rawInput = (repoOverride ?: settings.value.githubRepo).trim()
        val source = GitHubUpdateChecker.resolveUpdateSource(rawInput)
        if (source == null) {
            if (manual) {
                _updateState.update {
                    it.copy(statusMessage = "Nhập owner/repo GitHub hoặc đường dẫn .json hợp lệ trước khi kiểm tra.")
                }
            }
            return
        }

        val normalized = when (source) {
            is GitHubUpdateChecker.UpdateSource.GitHubRepo -> source.slug
            is GitHubUpdateChecker.UpdateSource.DirectJsonUrl -> source.url
        }

        if (normalized != settings.value.githubRepo) {
            updateSettings { it.copy(githubRepo = normalized) }
        }

        viewModelScope.launch {
            _updateState.update {
                it.copy(
                    isChecking = true,
                    statusMessage = if (manual) "Đang kiểm tra phiên bản mới..." else null
                )
            }
            val result = GitHubUpdateChecker.checkLatestRelease(
                repoInput = normalized,
                currentVersion = BuildConfig.VERSION_NAME
            )
            result.fold(
                onSuccess = { info ->
                    val statusMsg = if (info.isNewer) {
                        "Đã có bản mới ${info.tagName} (hiện tại: v${BuildConfig.VERSION_NAME})"
                    } else {
                        "Đang dùng bản mới nhất v${BuildConfig.VERSION_NAME} (trên mạng: ${info.tagName})"
                    }
                    _updateState.update {
                        it.copy(
                            isChecking = false,
                            releaseInfo = info,
                            showUpdateDialog = info.isNewer,
                            statusMessage = statusMsg
                        )
                    }
                },
                onFailure = { err ->
                    _updateState.update {
                        it.copy(
                            isChecking = false,
                            statusMessage = if (manual) err.message else null
                        )
                    }
                }
            )
        }
    }

    fun checkAndLaunchUpdate(
        repoOverride: String?,
        onLaunchDownloadUrl: (String) -> Unit
    ) {
        val rawInput = (repoOverride ?: settings.value.githubRepo)
            .trim()
            .ifBlank { PrinterSettings.DEFAULT_GITHUB_REPO }
        val source = GitHubUpdateChecker.resolveUpdateSource(rawInput)
        if (source == null) {
            _updateState.update {
                it.copy(statusMessage = "Hãy nhập GitHub (owner/repo) hoặc link .json vào ô phía trên.")
            }
            return
        }

        val normalized = when (source) {
            is GitHubUpdateChecker.UpdateSource.GitHubRepo -> source.slug
            is GitHubUpdateChecker.UpdateSource.DirectJsonUrl -> source.url
        }
        val sameSource = normalized == settings.value.githubRepo
        if (!sameSource) {
            updateSettings { it.copy(githubRepo = normalized) }
        }

        val existing = _updateState.value.releaseInfo
        if (sameSource && existing != null && existing.isNewer) {
            val targetUrl = (existing.apkDownloadUrl ?: existing.htmlUrl).trim()
            if (targetUrl.isNotBlank()) {
                onLaunchDownloadUrl(targetUrl)
                return
            }
        }

        viewModelScope.launch {
            _updateState.update {
                it.copy(
                    isChecking = true,
                    statusMessage = "Đang kiểm tra và tải bản cập nhật..."
                )
            }
            val result = GitHubUpdateChecker.checkLatestRelease(
                repoInput = normalized,
                currentVersion = BuildConfig.VERSION_NAME
            )
            result.fold(
                onSuccess = { info ->
                    val targetUrl = (info.apkDownloadUrl ?: info.htmlUrl).trim()
                    val statusMsg = if (info.isNewer) {
                        "Đang mở tải bản mới ${info.tagName}..."
                    } else {
                        "Đang dùng bản mới nhất v${BuildConfig.VERSION_NAME} (trên mạng: ${info.tagName})"
                    }
                    _updateState.update {
                        it.copy(
                            isChecking = false,
                            releaseInfo = info,
                            showUpdateDialog = false,
                            statusMessage = statusMsg
                        )
                    }
                    if (info.isNewer && targetUrl.isNotBlank()) {
                        onLaunchDownloadUrl(targetUrl)
                    }
                },
                onFailure = { err ->
                    _updateState.update {
                        it.copy(
                            isChecking = false,
                            statusMessage = err.message
                        )
                    }
                }
            )
        }
    }

    fun openUpdateDialog() {
        if (_updateState.value.releaseInfo != null) {
            _updateState.update { it.copy(showUpdateDialog = true) }
        }
    }

    fun dismissUpdateDialog() {
        _updateState.update { it.copy(showUpdateDialog = false) }
    }

    fun updateSettings(transform: (PrinterSettings) -> PrinterSettings) {
        viewModelScope.launch {
            settingsRepo.updateSettings(transform)
        }
    }

    fun showMessage(message: String) {
        _toastMessage.value = message
    }

    fun consumeMessage() {
        _toastMessage.value = null
    }
}
