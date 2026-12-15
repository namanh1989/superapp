package com.example.ui

import android.content.Intent
import android.net.Uri
import android.webkit.ValueCallback
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.printer.LabelPrinterViewModel
import com.example.printer.LabelWebView
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldConnected

@Composable
fun MainScreen(viewModel: LabelPrinterViewModel) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val usbDevices by viewModel.usbDevices.collectAsStateWithLifecycle()
    val selectedDeviceId by viewModel.selectedDeviceId.collectAsStateWithLifecycle()
    val usbLog by viewModel.usbLog.collectAsStateWithLifecycle()
    val webState by viewModel.webState.collectAsStateWithLifecycle()
    val previewState by viewModel.previewState.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    var showUsbSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showQuickToolsSheet by remember { mutableStateOf(false) }
    var showAddressEditor by remember { mutableStateOf(false) }
    var addressDraft by remember(webState.currentUrl) { mutableStateOf(webState.currentUrl) }

    var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

    val webFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        pendingFileCallback?.onReceiveValue(uris.toTypedArray())
        pendingFileCallback = null
    }

    val labelPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.openPreviewFromImageUri(uri)
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        val msg = toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeMessage()
    }

    val activeDevice = remember(usbDevices, selectedDeviceId) {
        usbDevices.firstOrNull { it.deviceId == selectedDeviceId }
    }
    val isPrinterReady = activeDevice != null && activeDevice.hasPermission

    BackHandler(enabled = showUsbSheet || showSettingsSheet || showQuickToolsSheet || previewState.showPreviewSheet || webState.canGoBack) {
        when {
            previewState.showPreviewSheet -> viewModel.dismissPreview()
            showUsbSheet -> showUsbSheet = false
            showSettingsSheet -> showSettingsSheet = false
            showQuickToolsSheet -> showQuickToolsSheet = false
            webState.canGoBack -> viewModel.goBackWeb()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                shadowElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // USB status pill
                        val statusColor = when {
                            isPrinterReady -> EmeraldConnected
                            activeDevice != null -> AmberWarning
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(
                                    width = 1.dp,
                                    color = if (isPrinterReady) EmeraldConnected.copy(alpha = 0.5f)
                                    else MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    viewModel.usbPrinterManager.refreshDevices()
                                    showUsbSheet = true
                                }
                                .padding(horizontal = 12.dp)
                                .testTag("usb_status_chip"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(statusColor)
                            )
                            Icon(
                                imageVector = Icons.Outlined.Usb,
                                contentDescription = "Trạng thái máy in USB",
                                tint = statusColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        isPrinterReady -> activeDevice!!.displayName
                                        activeDevice != null -> "Cấp quyền: ${activeDevice.displayName}"
                                        else -> "Chưa cắm Xprinter USB"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${settings.protocol.name} · ${settings.labelPreset.title.substringBefore(" (")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }

                        IconButton(
                            onClick = { showAddressEditor = !showAddressEditor },
                            modifier = Modifier.testTag("url_bar_toggle")
                        ) {
                            Icon(Icons.Outlined.Language, contentDescription = "Đổi link web")
                        }

                        IconButton(
                            onClick = { viewModel.reloadWeb() },
                            modifier = Modifier.testTag("reload_button")
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Tải lại trang")
                        }

                        if (updateState.releaseInfo?.isNewer == true) {
                            IconButton(
                                onClick = { viewModel.openUpdateDialog() },
                                modifier = Modifier.testTag("update_available_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.SystemUpdate,
                                    contentDescription = "Có bản cập nhật mới",
                                    tint = EmeraldConnected
                                )
                            }
                        }

                        IconButton(
                            onClick = { showSettingsSheet = true },
                            modifier = Modifier.testTag("settings_button")
                        ) {
                            Icon(Icons.Outlined.Settings, contentDescription = "Cài đặt máy in")
                        }
                    }

                    AnimatedVisibility(visible = showAddressEditor) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .padding(bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(
                                onClick = { viewModel.goBackWeb() },
                                enabled = webState.canGoBack
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Quay lại")
                            }
                            OutlinedTextField(
                                value = addressDraft,
                                onValueChange = { addressDraft = it },
                                singleLine = true,
                                placeholder = { Text("https://...") },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                keyboardActions = KeyboardActions(
                                    onGo = {
                                        viewModel.navigateToUrl(addressDraft)
                                        showAddressEditor = false
                                    }
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    viewModel.goHomeWeb()
                                    showAddressEditor = false
                                },
                                modifier = Modifier.testTag("home_button")
                            ) {
                                Icon(Icons.Outlined.Home, contentDescription = "Trang chủ")
                            }
                        }
                    }

                    if (webState.isLoading) {
                        LinearProgressIndicator(
                            progress = { (webState.progress / 100f).coerceIn(0.05f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                        )
                    }
                }
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { showQuickToolsSheet = true },
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("quick_tools_button")
                    ) {
                        Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ảnh / Mẫu")
                    }

                    Button(
                        onClick = { viewModel.captureCurrentWebPageAndPreview() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("print_label_button")
                    ) {
                        Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "In Nhãn Trực Tiếp",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LabelWebView(
                initialUrl = settings.webUrl,
                bridge = viewModel.bridge,
                modifier = Modifier.fillMaxSize(),
                onWebViewCreated = { viewModel.attachWebView(it) },
                onUrlChanged = { viewModel.updateWebUrlState(it) },
                onTitleChanged = { viewModel.updateWebTitle(it) },
                onProgressChanged = { viewModel.updateWebProgress(it) },
                onLoadingChanged = { viewModel.updateWebLoading(it) },
                onNavigationStateChanged = { back, fwd -> viewModel.updateNavigationState(back, fwd) },
                onError = { viewModel.updateWebError(it) },
                onDataImageDownload = { bmp ->
                    viewModel.openPreviewWithBitmap(bmp, "Ảnh tải từ web")
                },
                onFileChooserRequested = { callback ->
                    pendingFileCallback?.onReceiveValue(emptyArray())
                    pendingFileCallback = callback
                    webFilePickerLauncher.launch("*/*")
                }
            )

            val errorMsg = webState.errorMessage
            if (errorMsg != null) {
                Surface(
                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.96f),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WifiOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(52.dp)
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Không mở được trang web",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = errorMsg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = { showQuickToolsSheet = true }) {
                                Text("In Ảnh / Nhãn Mẫu")
                            }
                            Button(onClick = { viewModel.reloadWeb() }) {
                                Text("Thử tải lại")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showUsbSheet) {
        UsbPrinterSheet(
            devices = usbDevices,
            selectedDeviceId = selectedDeviceId,
            usbLog = usbLog,
            settings = settings,
            onDismiss = { showUsbSheet = false },
            onRefresh = { viewModel.usbPrinterManager.refreshDevices() },
            onSelectOrAuthorize = { id -> viewModel.usbPrinterManager.selectDevice(id) },
            onTestPrint = { viewModel.printTestPage() },
            onOpenSettings = { showSettingsSheet = true }
        )
    }

    if (previewState.showPreviewSheet) {
        PrintPreviewSheet(
            previewState = previewState,
            settings = settings,
            activeDevice = activeDevice,
            onDismiss = { viewModel.dismissPreview() },
            onCopiesChange = { delta -> viewModel.updatePreviewCopies(delta) },
            onUpdateSettings = { transform -> viewModel.updateSettings(transform) },
            onPrintClick = { viewModel.printCurrentPreview() },
            onConnectUsbClick = {
                viewModel.usbPrinterManager.refreshDevices()
                if (activeDevice != null && !activeDevice.hasPermission) {
                    viewModel.usbPrinterManager.requestPermission(activeDevice.deviceId)
                } else {
                    showUsbSheet = true
                }
            }
        )
    }

    if (showSettingsSheet) {
        PrinterSettingsSheet(
            settings = settings,
            updateState = updateState,
            onDismiss = { showSettingsSheet = false },
            onUpdateSettings = { transform -> viewModel.updateSettings(transform) },
            onSaveAndOpenUrl = { url -> viewModel.navigateToUrl(url, saveAsDefault = true) },
            onCheckUpdates = { repo -> viewModel.checkForUpdates(repoOverride = repo, manual = true) }
        )
    }

    if (showQuickToolsSheet) {
        QuickToolsSheet(
            onDismiss = { showQuickToolsSheet = false },
            onPickPhoto = {
                labelPhotoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onCreateCustomLabel = { title, subtitle, code, note ->
                viewModel.openQuickCustomLabelPreview(title, subtitle, code, note)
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
