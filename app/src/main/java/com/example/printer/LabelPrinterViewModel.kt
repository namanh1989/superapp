package com.example.printer

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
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
    val pageTitle: String = "SuperApp Label",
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
    val copies: Int = 1,
    val sourceLabel: String = "Trang Web"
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

    val settings: StateFlow<PrinterSettings> = settingsRepo.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = PrinterSettings()
    )

    val usbDevices: StateFlow<List<UsbPrinterDeviceInfo>> = usbPrinterManager.devices
    val selectedDeviceId: StateFlow<Int?> = usbPrinterManager.selectedDeviceId
    val usbLog: StateFlow<String> = usbPrinterManager.lastLog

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
        usbPrinterManager = usbPrinterManager,
        settingsProvider = { settings.value },
        scope = viewModelScope,
        webViewProvider = { webViewRef },
        onRequestPrintCurrentPage = { captureCurrentWebPageAndPreview() },
        onPrintBitmapRequested = { bmp -> openPreviewWithBitmap(bmp, "Từ trang web") },
        onPrintStatusMessage = { msg -> showMessage(msg) }
    )

    init {
        usbPrinterManager.register()
        viewModelScope.launch {
            settings.collect { s ->
                if (_previewState.value.showPreviewSheet && _previewState.value.sourceBitmap != null) {
                    regenerateMonochromePreview(_previewState.value.sourceBitmap!!, s)
                }
            }
        }
        viewModelScope.launch {
            val saved = settingsRepo.settings.first()
            if (saved.autoCheckUpdates && saved.githubRepo.isNotBlank()) {
                checkForUpdates(repoOverride = saved.githubRepo, manual = false)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        usbPrinterManager.unregister()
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

    fun captureCurrentWebPageAndPreview() {
        val wv = webViewRef
        if (wv == null) {
            showMessage("WebView chưa sẵn sàng.")
            return
        }
        val bmp = captureWebViewVisibleBitmap(wv)
        if (bmp == null) {
            showMessage("Không chụp được nội dung nhãn trên màn hình.")
            return
        }
        openPreviewWithBitmap(bmp, "Trang web hiện tại")
    }

    fun openPreviewFromImageUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val bmp = runCatching {
                getApplication<Application>().contentResolver.openInputStream(uri)?.use { stream ->
                    android.graphics.BitmapFactory.decodeStream(stream)
                }
            }.getOrNull()

            if (bmp != null) {
                openPreviewWithBitmap(bmp, "Ảnh từ máy")
            } else {
                showMessage("Không thể đọc ảnh đã chọn.")
            }
        }
    }

    fun openQuickCustomLabelPreview(
        title: String,
        subtitle: String,
        barcodeText: String,
        note: String
    ) {
        viewModelScope.launch(Dispatchers.Default) {
            val preset = settings.value.labelPreset
            val w = preset.widthPx
            val h = preset.heightPx ?: 420
            val bmp = renderQuickLabelBitmap(w, h, title, subtitle, barcodeText, note)
            openPreviewWithBitmap(bmp, "Nhãn tự tạo")
        }
    }

    fun openPreviewWithBitmap(bitmap: Bitmap, sourceLabel: String) {
        val currentSettings = settings.value
        _previewState.update {
            it.copy(
                showPreviewSheet = true,
                sourceBitmap = bitmap,
                copies = currentSettings.defaultCopies,
                sourceLabel = sourceLabel,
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

    fun checkForUpdates(repoOverride: String? = null, manual: Boolean = true) {
        val rawRepo = (repoOverride ?: settings.value.githubRepo).trim()
        val normalized = GitHubUpdateChecker.normalizeRepoSlug(rawRepo)
        if (normalized == null) {
            if (manual) {
                _updateState.update {
                    it.copy(statusMessage = "Nhập đúng dạng owner/repo hoặc link GitHub trước khi kiểm tra.")
                }
            }
            return
        }

        if (normalized != settings.value.githubRepo) {
            updateSettings { it.copy(githubRepo = normalized) }
        }

        viewModelScope.launch {
            _updateState.update {
                it.copy(
                    isChecking = true,
                    statusMessage = if (manual) "Đang kiểm tra phiên bản mới trên GitHub..." else null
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
                        "Bạn đang dùng bản mới nhất (v${BuildConfig.VERSION_NAME})"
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

    fun openUpdateDialog() {
        if (_updateState.value.releaseInfo != null) {
            _updateState.update { it.copy(showUpdateDialog = true) }
        }
    }

    fun dismissUpdateDialog() {
        _updateState.update { it.copy(showUpdateDialog = false) }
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
                when (currentSettings.protocol) {
                    PrinterProtocol.TSPL -> ThermalImageEncoder.encodeTsplBitmapCommand(
                        monochromeBitmap = preview,
                        widthMm = currentSettings.labelPreset.widthMm,
                        heightMm = currentSettings.labelPreset.heightMm,
                        gapMm = currentSettings.labelPreset.gapMm,
                        density = currentSettings.density,
                        speed = currentSettings.speed,
                        copies = copies,
                        invertBits = currentSettings.invertTsplBits
                    )
                    PrinterProtocol.ESC_POS -> ThermalImageEncoder.encodeEscPosRasterCommand(
                        monochromeBitmap = preview,
                        autoCut = currentSettings.autoCutEscPos,
                        copies = copies
                    )
                }
            }

            val result = usbPrinterManager.sendRawBytes(payload)
            _previewState.update { it.copy(isPrinting = false) }

            result.fold(
                onSuccess = { bytesSent ->
                    showMessage("Đã in $copies nhãn qua USB (${bytesSent / 1024} KB)")
                    _previewState.update { it.copy(showPreviewSheet = false) }
                },
                onFailure = { err ->
                    showMessage(err.message ?: "Không thể in qua USB.")
                }
            )
        }
    }

    fun printTestPage() {
        val currentSettings = settings.value
        val activeDevice = usbDevices.value.firstOrNull { it.deviceId == selectedDeviceId.value }
        val printerName = activeDevice?.displayName ?: "Xprinter USB"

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
            val result = usbPrinterManager.sendRawBytes(payload)
            result.fold(
                onSuccess = { bytesSent ->
                    showMessage("Đã gửi nhãn in thử ($bytesSent bytes)")
                },
                onFailure = { err ->
                    showMessage(err.message ?: "In thử thất bại.")
                }
            )
        }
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

    private fun renderQuickLabelBitmap(
        widthPx: Int,
        heightPx: Int,
        title: String,
        subtitle: String,
        barcodeText: String,
        note: String
    ): Bitmap {
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)

        val borderPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        canvas.drawRect(12f, 12f, widthPx - 12f, heightPx - 12f, borderPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = (widthPx * 0.068f).coerceIn(26f, 54f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = (widthPx * 0.045f).coerceIn(18f, 36f)
            typeface = Typeface.DEFAULT
        }
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = (widthPx * 0.044f).coerceIn(18f, 34f)
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
        }

        val pad = 32f
        var y = pad + titlePaint.textSize
        canvas.drawText(title.ifBlank { "NHÃN VẬN ĐƠN" }, pad, y, titlePaint)
        y += bodyPaint.textSize * 1.4f
        if (subtitle.isNotBlank()) {
            canvas.drawText(subtitle, pad, y, bodyPaint)
            y += bodyPaint.textSize * 1.3f
        }

        // Divider
        val linePaint = Paint().apply {
            color = Color.BLACK
            strokeWidth = 2.5f
        }
        canvas.drawLine(pad, y, widthPx - pad, y, linePaint)
        y += 28f

        if (note.isNotBlank()) {
            canvas.drawText(note, pad, y + bodyPaint.textSize, bodyPaint)
            y += bodyPaint.textSize * 1.8f
        }

        // Crisp deterministic Code-style barcode bars from barcodeText
        val code = barcodeText.ifBlank { "XP-88019234" }
        val barAreaTop = y + 10f
        val barAreaBottom = (heightPx - 64f).coerceAtLeast(barAreaTop + 60f)
        val barAreaLeft = pad + 12f
        val barAreaRight = widthPx - pad - 12f
        val barFill = Paint().apply { color = Color.BLACK }

        val pattern = buildList {
            add(3); add(1); add(2); add(1)
            code.forEach { ch ->
                val v = ch.code
                add(((v shr 0) and 3) + 1)
                add(((v shr 2) and 2) + 1)
                add(((v shr 4) and 3) + 1)
                add(((v shr 6) and 2) + 1)
            }
            add(3); add(1); add(2); add(2)
        }
        val totalUnits = pattern.sum().coerceAtLeast(1)
        val unitWidth = (barAreaRight - barAreaLeft) / totalUnits.toFloat()
        var cursor = barAreaLeft
        pattern.forEachIndexed { idx, units ->
            val segW = units * unitWidth
            if (idx % 2 == 0) {
                canvas.drawRect(cursor, barAreaTop, cursor + segW, barAreaBottom, barFill)
            }
            cursor += segW
        }

        canvas.drawText(code, widthPx / 2f, barAreaBottom + monoPaint.textSize + 6f, monoPaint)
        return bmp
    }
}
