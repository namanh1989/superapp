package com.example.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.webkit.ValueCallback
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.printer.AppUiStyle
import com.example.printer.LabelPrinterViewModel
import com.example.printer.LabelWebView
import com.example.printer.WebBrowserUiState
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanBright
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldConnected
import com.example.ui.theme.ExpressOrange
import com.example.ui.theme.ExpressOrangeBright
import com.example.ui.theme.LocalAppUiStyle
import com.example.ui.theme.SumsElectricCyan
import com.example.ui.theme.SumsIndigo
import kotlinx.coroutines.flow.StateFlow

@Composable
fun MainScreen(viewModel: LabelPrinterViewModel) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val usbDevices by viewModel.usbDevices.collectAsStateWithLifecycle()
    val selectedUsbId by viewModel.selectedUsbDeviceId.collectAsStateWithLifecycle()
    val btDevices by viewModel.bluetoothDevices.collectAsStateWithLifecycle()
    val activeBtAddr by viewModel.activeBluetoothAddress.collectAsStateWithLifecycle()
    val previewState by viewModel.previewState.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()

    var showSettingsSheet by remember { mutableStateOf(false) }
    var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

    val webFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        pendingFileCallback?.onReceiveValue(uris.toTypedArray())
        pendingFileCallback = null
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results.values.all { it }
        if (granted) {
            viewModel.bluetoothPrinterManager.refreshPairedDevices()
            viewModel.bluetoothPrinterManager.startDiscovery()
        } else {
            viewModel.showMessage("Cần cấp quyền Bluetooth để tìm và kết nối máy in.")
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    SnackbarObserver(
        toastMessageFlow = viewModel.toastMessage,
        snackbarHostState = snackbarHostState,
        onConsumed = { viewModel.consumeMessage() }
    )

    val (printerSummary, isPrinterReady) = remember(
        settings,
        usbDevices,
        selectedUsbId,
        btDevices,
        activeBtAddr
    ) {
        viewModel.activePrinterSummary(settings)
    }

    WebBackHandler(
        webStateFlow = viewModel.webState,
        showSettingsSheet = showSettingsSheet,
        showPreviewSheet = previewState.showPreviewSheet,
        onDismissPreview = { viewModel.dismissPreview() },
        onDismissSettings = { showSettingsSheet = false },
        onWebBack = { viewModel.goBackWeb() }
    )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(16.dp),
                    containerColor = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Isolated WebView wrapper so progress/toast updates never trigger unnecessary resets
            WebViewViewport(
                initialUrl = remember { settings.webUrl },
                viewModel = viewModel,
                onFileChooserRequested = { callback ->
                    pendingFileCallback?.onReceiveValue(emptyArray())
                    pendingFileCallback = callback
                    webFilePickerLauncher.launch("*/*")
                }
            )

            // Smooth animated loading progress bar
            WebLoadingProgressBar(
                webStateFlow = viewModel.webState,
                modifier = Modifier.align(Alignment.TopStart)
            )

            // Smooth web error overlay
            WebErrorOverlay(
                webStateFlow = viewModel.webState,
                onOpenSettings = { showSettingsSheet = true },
                onReload = { viewModel.reloadWeb() }
            )

            // Only control on main screen: compact top-right Settings button with live status dot
            FloatingSettingsOverlay(
                isPrinterReady = isPrinterReady,
                hasUpdate = updateState.releaseInfo?.isNewer == true,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.refreshPrintersAsync()
                    showSettingsSheet = true
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 10.dp)
            )
        }
    }

    if (previewState.showPreviewSheet) {
        PrintPreviewSheet(
            previewState = previewState,
            settings = settings,
            printerSummary = printerSummary,
            isPrinterReady = isPrinterReady,
            onDismiss = { viewModel.dismissPreview() },
            onPrintClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.printCurrentPreview()
            }
        )
    }

    if (showSettingsSheet) {
        val usbLog by viewModel.usbLog.collectAsStateWithLifecycle()
        val isScanningBt by viewModel.isScanningBluetooth.collectAsStateWithLifecycle()
        val btLog by viewModel.bluetoothLog.collectAsStateWithLifecycle()
        val isConnectingBt by viewModel.isConnectingBluetooth.collectAsStateWithLifecycle()

        PrinterSettingsSheet(
            settings = settings,
            webStateFlow = viewModel.webState,
            printerSummary = printerSummary,
            isPrinterReady = isPrinterReady,
            usbDevices = usbDevices,
            selectedUsbId = selectedUsbId,
            usbLog = usbLog,
            btDevices = btDevices,
            activeBtAddr = activeBtAddr,
            isConnectingBt = isConnectingBt,
            isScanningBt = isScanningBt,
            btLog = btLog,
            updateState = updateState,
            onDismiss = { showSettingsSheet = false },
            onWebBack = { viewModel.goBackWeb() },
            onWebReload = { viewModel.reloadWeb() },
            onWebHome = { viewModel.goHomeWeb() },
            onSaveAndOpenUrl = { url -> viewModel.navigateToUrl(url, saveAsDefault = true) },
            onUpdateSettings = { transform -> viewModel.updateSettings(transform) },
            onRefreshUsb = { viewModel.usbPrinterManager.refreshDevices() },
            onSelectUsb = { id -> viewModel.usbPrinterManager.selectDevice(id) },
            onScanBluetooth = {
                val perms = viewModel.bluetoothPrinterManager.requiredRuntimePermissions()
                if (perms.isNotEmpty() &&
                    (!viewModel.bluetoothPrinterManager.hasConnectPermission() ||
                        !viewModel.bluetoothPrinterManager.hasScanPermission())
                ) {
                    btPermissionLauncher.launch(perms)
                } else {
                    viewModel.bluetoothPrinterManager.startDiscovery()
                }
            },
            onOpenSystemBluetooth = {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                }
            },
            onSelectBluetooth = { dev -> viewModel.selectBluetoothPrinter(dev) },
            onPreConnectBluetooth = { viewModel.preConnectBluetooth() },
            onDisconnectBluetooth = { viewModel.disconnectBluetooth() },
            onTestPrint = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.printTestPage()
            },
            onCheckUpdates = { repo ->
                viewModel.checkAndLaunchUpdate(repoOverride = repo) { url ->
                    runCatching {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                        context.startActivity(intent)
                    }.onFailure {
                        viewModel.showMessage("Không mở được trình duyệt tải bản cập nhật.")
                    }
                }
            },
            onOpenUpdateDialog = {
                val info = updateState.releaseInfo
                val targetUrl = (info?.apkDownloadUrl ?: info?.htmlUrl).orEmpty().trim()
                if (targetUrl.isNotBlank()) {
                    showSettingsSheet = false
                    runCatching {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl))
                        context.startActivity(intent)
                    }.onFailure {
                        viewModel.showMessage("Không mở được trình duyệt tải bản cập nhật.")
                    }
                } else {
                    showSettingsSheet = false
                    viewModel.openUpdateDialog()
                }
            }
        )
    }

    val releaseForDialog = updateState.releaseInfo
    if (updateState.showUpdateDialog && releaseForDialog != null) {
        UpdateAvailableDialog(
            release = releaseForDialog,
            onDismiss = { viewModel.dismissUpdateDialog() },
            onOpenDownload = { url ->
                viewModel.dismissUpdateDialog()
                runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    context.startActivity(intent)
                }.onFailure {
                    viewModel.showMessage("Không mở được trình duyệt tải bản cập nhật.")
                }
            }
        )
    }
}

@Composable
private fun WebViewViewport(
    initialUrl: String,
    viewModel: LabelPrinterViewModel,
    onFileChooserRequested: (ValueCallback<Array<Uri>>) -> Unit
) {
    LabelWebView(
        initialUrl = initialUrl,
        bridge = viewModel.bridge,
        modifier = Modifier.fillMaxSize(),
        onWebViewCreated = { viewModel.attachWebView(it) },
        onUrlChanged = { viewModel.updateWebUrlState(it) },
        onTitleChanged = { viewModel.updateWebTitle(it) },
        onProgressChanged = { viewModel.updateWebProgress(it) },
        onLoadingChanged = { viewModel.updateWebLoading(it) },
        onNavigationStateChanged = { back, fwd ->
            viewModel.updateNavigationState(back, fwd)
        },
        onError = { viewModel.updateWebError(it) },
        onDataImageDownload = { bmp ->
            viewModel.openPreviewWithBitmap(bmp)
        },
        onFileChooserRequested = onFileChooserRequested,
        onFlushCookies = { viewModel.flushWebSession() }
    )
}

@Composable
private fun SnackbarObserver(
    toastMessageFlow: StateFlow<String?>,
    snackbarHostState: SnackbarHostState,
    onConsumed: () -> Unit
) {
    val toastMessage by toastMessageFlow.collectAsStateWithLifecycle()
    LaunchedEffect(toastMessage) {
        val msg = toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = msg,
            duration = SnackbarDuration.Short
        )
        onConsumed()
    }
}

@Composable
private fun WebBackHandler(
    webStateFlow: StateFlow<WebBrowserUiState>,
    showSettingsSheet: Boolean,
    showPreviewSheet: Boolean,
    onDismissPreview: () -> Unit,
    onDismissSettings: () -> Unit,
    onWebBack: () -> Unit
) {
    val webState by webStateFlow.collectAsStateWithLifecycle()
    BackHandler(enabled = showSettingsSheet || showPreviewSheet || webState.canGoBack) {
        when {
            showPreviewSheet -> onDismissPreview()
            showSettingsSheet -> onDismissSettings()
            webState.canGoBack -> onWebBack()
        }
    }
}

@Composable
private fun FloatingSettingsOverlay(
    isPrinterReady: Boolean,
    hasUpdate: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val imeInsets = WindowInsets.ime
    val thresholdPx = remember(density) { with(density) { 48.dp.toPx() } }
    val isKeyboardOpen by remember(imeInsets, density, thresholdPx) {
        derivedStateOf { imeInsets.getBottom(density) > thresholdPx }
    }
    FloatingSettingsButton(
        visible = !isKeyboardOpen,
        isPrinterReady = isPrinterReady,
        hasUpdate = hasUpdate,
        onClick = onClick,
        modifier = modifier
    )
}

@Composable
private fun WebLoadingProgressBar(
    webStateFlow: StateFlow<WebBrowserUiState>,
    modifier: Modifier = Modifier
) {
    val webState by webStateFlow.collectAsStateWithLifecycle()
    val progressState = animateFloatAsState(
        targetValue = (webState.progress / 100f).coerceIn(0.05f, 1f),
        animationSpec = tween(durationMillis = 160),
        label = "web_progress"
    )

    val uiStyle = LocalAppUiStyle.current
    val monoPrimary = MaterialTheme.colorScheme.primary
    val progressBrush = remember(uiStyle, monoPrimary) {
        when (uiStyle) {
            AppUiStyle.SUMS_LABS -> Brush.horizontalGradient(listOf(SumsElectricCyan, SumsIndigo))
            AppUiStyle.EXPRESS -> Brush.horizontalGradient(listOf(ExpressOrange, ExpressOrangeBright))
            AppUiStyle.GLASS -> Brush.horizontalGradient(listOf(CyanPrimary, CyanBright))
            AppUiStyle.MONO -> Brush.horizontalGradient(listOf(monoPrimary, monoPrimary))
        }
    }

    AnimatedVisibility(
        visible = webState.isLoading,
        enter = fadeIn(tween(120)),
        exit = fadeOut(tween(240)),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .graphicsLayer {
                    scaleX = progressState.value
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
                .background(progressBrush)
        )
    }
}

@Composable
private fun WebErrorOverlay(
    webStateFlow: StateFlow<WebBrowserUiState>,
    onOpenSettings: () -> Unit,
    onReload: () -> Unit
) {
    val webState by webStateFlow.collectAsStateWithLifecycle()
    val errorMsg = webState.errorMessage

    AnimatedVisibility(
        visible = errorMsg != null,
        enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.96f, animationSpec = tween(180)),
        exit = fadeOut(tween(140))
    ) {
        if (errorMsg != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.96f))
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp,
                    modifier = Modifier
                        .widthIn(max = 400.dp)
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outline,
                            RoundedCornerShape(22.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.errorContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WifiOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Text(
                            text = "Không tải được trang web",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = errorMsg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenSettings,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("Cài đặt", maxLines = 1)
                            }
                            Button(
                                onClick = onReload,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("Tải lại", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingSettingsButton(
    visible: Boolean,
    isPrinterReady: Boolean,
    hasUpdate: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "settings_btn_scale"
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)) + scaleIn(
            initialScale = 0.82f,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
        ),
        exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.82f, animationSpec = tween(120)),
        modifier = modifier
    ) {
        val uiStyle = LocalAppUiStyle.current
        val dotColor = if (isPrinterReady) EmeraldConnected else AmberWarning
        val buttonShape = if (uiStyle == AppUiStyle.MONO) RoundedCornerShape(12.dp) else CircleShape
        Surface(
            shape = buttonShape,
            color = MaterialTheme.colorScheme.surface.copy(alpha = if (uiStyle == AppUiStyle.GLASS) 0.85f else 0.94f),
            shadowElevation = if (uiStyle == AppUiStyle.MONO) 2.dp else 8.dp,
            tonalElevation = if (uiStyle == AppUiStyle.MONO) 0.dp else 4.dp,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(48.dp)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .border(
                    width = 1.dp,
                    color = when {
                        hasUpdate -> EmeraldConnected
                        isPrinterReady -> EmeraldConnected.copy(alpha = 0.55f)
                        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)
                    },
                    shape = buttonShape
                )
                .clip(buttonShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.material3.ripple(),
                    onClick = onClick
                )
                .testTag("settings_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "Mở cài đặt",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 7.dp, end = 7.dp)
                ) {
                    PulsingStatusDot(color = dotColor, isActive = isPrinterReady)
                }
            }
        }
    }
}
