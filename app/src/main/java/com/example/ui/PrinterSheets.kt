package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BluetoothConnected
import androidx.compose.material.icons.outlined.BluetoothSearching
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SettingsEthernet
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.printer.AppUiStyle
import com.example.printer.BluetoothPrinterDeviceInfo
import com.example.printer.DitherMode
import com.example.printer.LabelPreset
import com.example.printer.PrinterProtocol
import com.example.printer.PrinterSettings
import com.example.printer.TransportMode
import com.example.printer.UpdateUiState
import com.example.printer.UsbPrinterDeviceInfo
import com.example.printer.WebBrowserUiState
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldConnected
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrinterSettingsSheet(
    settings: PrinterSettings,
    webStateFlow: StateFlow<WebBrowserUiState>,
    printerSummary: String,
    isPrinterReady: Boolean,
    usbDevices: List<UsbPrinterDeviceInfo>,
    selectedUsbId: Int?,
    usbLog: String,
    btDevices: List<BluetoothPrinterDeviceInfo>,
    activeBtAddr: String?,
    isConnectingBt: Boolean,
    isScanningBt: Boolean,
    btLog: String,
    updateState: UpdateUiState,
    onDismiss: () -> Unit,
    onWebBack: () -> Unit,
    onWebReload: () -> Unit,
    onWebHome: () -> Unit,
    onSaveAndOpenUrl: (String) -> Unit,
    onUpdateSettings: ((PrinterSettings) -> PrinterSettings) -> Unit,
    onRefreshUsb: () -> Unit,
    onSelectUsb: (Int) -> Unit,
    onScanBluetooth: () -> Unit,
    onOpenSystemBluetooth: () -> Unit,
    onSelectBluetooth: (BluetoothPrinterDeviceInfo) -> Unit,
    onPreConnectBluetooth: () -> Unit,
    onDisconnectBluetooth: () -> Unit,
    onTestPrint: () -> Unit,
    onCheckUpdates: (String) -> Unit,
    onOpenUpdateDialog: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = LocalHapticFeedback.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var urlField by remember(settings.webUrl) { mutableStateOf(settings.webUrl) }
    var repoField by remember(settings.githubRepo) { mutableStateOf(settings.githubRepo) }

    val tabScroll0 = rememberScrollState()
    val tabScroll1 = rememberScrollState()
    val tabScroll2 = rememberScrollState()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            val isCompact = maxWidth < 350.dp
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = if (isCompact) 14.dp else 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header + live status pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text("Cài Đặt", style = MaterialTheme.typography.headlineSmall)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isPrinterReady) EmeraldConnected else AmberWarning)
                            )
                            Text(
                                text = printerSummary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isPrinterReady) EmeraldConnected else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (updateState.releaseInfo?.isNewer == true) {
                        TextButton(onClick = onOpenUpdateDialog) {
                            Text("Bản mới ${updateState.releaseInfo.tagName}", color = EmeraldConnected)
                        }
                    } else {
                        IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Outlined.Close, contentDescription = "Đóng")
                        }
                    }
                }

                // Clean 3-tab selector
                val tabs = listOf("Máy in", "Khổ in", "Hệ thống")
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    tabs.forEachIndexed { index, label ->
                        SegmentedButton(
                            selected = selectedTab == index,
                            onClick = {
                                if (selectedTab != index) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedTab = index
                                }
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                            label = { Text(label, maxLines = 1) }
                        )
                    }
                }

                // Smooth horizontal animated tab body with preserved per-tab scroll state
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        val dir = if (targetState > initialState) 1 else -1
                        (slideInHorizontally(tween(180)) { dir * it / 5 } + fadeIn(tween(180)))
                            .togetherWith(slideOutHorizontally(tween(140)) { -dir * it / 6 } + fadeOut(tween(120)))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 470.dp),
                    label = "settings_tab_content"
                ) { tab ->
                    when (tab) {
                        0 -> PrinterConnectionsTab(
                            settings = settings,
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
                            scrollState = tabScroll0,
                            onUpdateSettings = onUpdateSettings,
                            onRefreshUsb = onRefreshUsb,
                            onSelectUsb = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectUsb(it)
                            },
                            onScanBluetooth = onScanBluetooth,
                            onOpenSystemBluetooth = onOpenSystemBluetooth,
                            onSelectBluetooth = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectBluetooth(it)
                            },
                            onPreConnectBluetooth = onPreConnectBluetooth,
                            onDisconnectBluetooth = onDisconnectBluetooth,
                            onTestPrint = onTestPrint
                        )

                        1 -> PaperAndQualityTab(
                            settings = settings,
                            scrollState = tabScroll1,
                            onUpdateSettings = onUpdateSettings
                        )

                        else -> SystemAndWebTab(
                            webStateFlow = webStateFlow,
                            settings = settings,
                            urlField = urlField,
                            repoField = repoField,
                            updateState = updateState,
                            scrollState = tabScroll2,
                            onUrlFieldChange = { urlField = it },
                            onRepoFieldChange = { repoField = it },
                            onDismiss = onDismiss,
                            onWebBack = onWebBack,
                            onWebReload = onWebReload,
                            onWebHome = onWebHome,
                            onSaveAndOpenUrl = onSaveAndOpenUrl,
                            onUpdateSettings = onUpdateSettings,
                            onCheckUpdates = onCheckUpdates,
                            onOpenUpdateDialog = onOpenUpdateDialog
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrinterConnectionsTab(
    settings: PrinterSettings,
    printerSummary: String,
    isPrinterReady: Boolean,
    usbDevices: List<UsbPrinterDeviceInfo>,
    selectedUsbId: Int?,
    usbLog: String,
    btDevices: List<BluetoothPrinterDeviceInfo>,
    activeBtAddr: String?,
    isConnectingBt: Boolean,
    isScanningBt: Boolean,
    btLog: String,
    scrollState: androidx.compose.foundation.ScrollState,
    onUpdateSettings: ((PrinterSettings) -> PrinterSettings) -> Unit,
    onRefreshUsb: () -> Unit,
    onSelectUsb: (Int) -> Unit,
    onScanBluetooth: () -> Unit,
    onOpenSystemBluetooth: () -> Unit,
    onSelectBluetooth: (BluetoothPrinterDeviceInfo) -> Unit,
    onPreConnectBluetooth: () -> Unit,
    onDisconnectBluetooth: () -> Unit,
    onTestPrint: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (settings.uiStyle == AppUiStyle.SUMS_LABS) {
            val targetNode = when {
                printerSummary.startsWith("USB") -> "USB"
                printerSummary.startsWith("BT") -> "BT"
                else -> "MÁY IN"
            }
            PropagationFlowBar(
                targetNodeLabel = targetNode,
                isReady = isPrinterReady,
                isBursting = false
            )
        }

        SettingsSectionCard(
            title = "Phương thức kết nối",
            icon = Icons.Outlined.SettingsEthernet
        ) {
            val modes = TransportMode.entries
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                modes.forEachIndexed { idx, mode ->
                    val shortName = when (mode) {
                        TransportMode.AUTO -> "Tự động"
                        TransportMode.USB -> "USB"
                        TransportMode.BLUETOOTH -> "Bluetooth"
                    }
                    SegmentedButton(
                        selected = settings.transportMode == mode,
                        onClick = { onUpdateSettings { it.copy(transportMode = mode) } },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = modes.size),
                        label = { Text(shortName, maxLines = 1) }
                    )
                }
            }
        }

        SettingsSectionCard(
            title = "USB OTG",
            icon = Icons.Outlined.Usb
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (usbDevices.isEmpty()) usbLog else "${usbDevices.size} thiết bị USB",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onRefreshUsb) {
                    Icon(Icons.Outlined.Refresh, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Quét lại")
                }
            }
            usbDevices.forEach { dev ->
                CleanDeviceRow(
                    title = dev.displayName,
                    subtitle = if (dev.hasPermission) "${dev.hexIds} · Sẵn sàng" else "Chạm để cấp quyền USB",
                    badge = if (dev.hasPermission) "Sẵn sàng" else null,
                    isSelected = dev.deviceId == selectedUsbId,
                    isReady = dev.hasPermission,
                    icon = Icons.Outlined.Usb,
                    onClick = { onSelectUsb(dev.deviceId) }
                )
            }
        }

        SettingsSectionCard(
            title = "Bluetooth (In nhanh Keep-Alive)",
            icon = Icons.Outlined.Bluetooth
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (btDevices.isEmpty()) btLog else "${btDevices.size} thiết bị",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row {
                    TextButton(onClick = onOpenSystemBluetooth) {
                        Text("Ghép nối")
                    }
                    TextButton(
                        onClick = onScanBluetooth,
                        modifier = Modifier.testTag("bt_scan_button")
                    ) {
                        if (isScanningBt) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.BluetoothSearching, null, Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(4.dp))
                        Text("Tìm")
                    }
                }
            }

            if (settings.savedBluetoothAddress.isNotBlank()) {
                val isKeepAliveActive = activeBtAddr == settings.savedBluetoothAddress
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BluetoothConnected,
                            contentDescription = null,
                            tint = if (isKeepAliveActive) EmeraldConnected else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isKeepAliveActive) "Đang giữ kết nối siêu tốc" else "Chưa giữ kết nối sẵn",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isKeepAliveActive) EmeraldConnected else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        enabled = !isConnectingBt,
                        onClick = { if (isKeepAliveActive) onDisconnectBluetooth() else onPreConnectBluetooth() }
                    ) {
                        if (isConnectingBt) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(if (isKeepAliveActive) "Ngắt" else "Kết nối sẵn")
                    }
                }
            }

            btDevices.forEach { dev ->
                val isSelected = dev.address == settings.savedBluetoothAddress
                val isKeepAlive = isSelected && activeBtAddr == dev.address
                CleanDeviceRow(
                    title = dev.displayName,
                    subtitle = "${dev.address} · ${if (dev.isBonded) "Đã ghép nối" else "Chạm để ghép nối"}",
                    badge = if (isKeepAlive) "Siêu tốc" else if (isSelected && dev.isBonded) "Đã chọn" else null,
                    isSelected = isSelected,
                    isReady = dev.isBonded && isSelected,
                    icon = Icons.Outlined.Bluetooth,
                    onClick = { onSelectBluetooth(dev) }
                )
            }
        }

        Button(
            onClick = onTestPrint,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("test_print_button")
        ) {
            Icon(Icons.Outlined.Print, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("In Thử")
        }
    }
}

@Composable
private fun PaperAndQualityTab(
    settings: PrinterSettings,
    scrollState: androidx.compose.foundation.ScrollState,
    onUpdateSettings: ((PrinterSettings) -> PrinterSettings) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SettingsSectionCard(
            title = "Chuẩn & Khổ giấy",
            icon = Icons.Outlined.Straighten
        ) {
            val protocols = PrinterProtocol.entries
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                protocols.forEachIndexed { idx, proto ->
                    SegmentedButton(
                        selected = settings.protocol == proto,
                        onClick = { onUpdateSettings { it.copy(protocol = proto) } },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = protocols.size),
                        label = {
                            Text(
                                if (proto == PrinterProtocol.TSPL) "TSPL (Nhãn)" else "ESC/POS (Cuộn)",
                                maxLines = 1
                            )
                        }
                    )
                }
            }

            // Strictly 3 web paper sizes: 100x50mm, 100x80mm, 100x100mm with proportional mini icons
            val presets = LabelPreset.entries
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { preset ->
                    val selected = settings.labelPreset == preset
                    val ratioHeight = when (preset) {
                        LabelPreset.LABEL_100x50 -> 15.dp
                        LabelPreset.LABEL_100x80 -> 23.dp
                        LabelPreset.LABEL_100x100 -> 28.dp
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                        modifier = Modifier
                            .weight(1f)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onUpdateSettings { it.copy(labelPreset = preset) } }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier.height(30.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(28.dp)
                                        .height(ratioHeight)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        )
                                        .border(
                                            width = 1.2.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            shape = RoundedCornerShape(3.dp)
                                        )
                                )
                            }
                            Text(
                                text = preset.title.replace(" ", ""),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        SettingsSectionCard(
            title = "Tốc độ & Chất lượng in",
            icon = Icons.Outlined.Speed
        ) {
            SettingSwitchRow(
                title = "In ngay không cần xem trước",
                checked = settings.instantPrintNoPreview,
                onCheckedChange = { v -> onUpdateSettings { it.copy(instantPrintNoPreview = v) } }
            )
            SettingSwitchRow(
                title = "Tự động cắt viền trắng",
                checked = settings.autoTrimWhitespace,
                onCheckedChange = { v -> onUpdateSettings { it.copy(autoTrimWhitespace = v) } }
            )
            SettingSwitchRow(
                title = "Chế độ ảnh mịn (logo/hình)",
                checked = settings.ditherMode == DitherMode.FLOYD_STEINBERG,
                onCheckedChange = { smooth ->
                    onUpdateSettings {
                        it.copy(
                            ditherMode = if (smooth) DitherMode.FLOYD_STEINBERG else DitherMode.THRESHOLD
                        )
                    }
                }
            )

            LabeledSlider(
                label = "Tương phản",
                value = settings.threshold,
                valueRange = 80f..220f,
                onValueCommit = { v -> onUpdateSettings { it.copy(threshold = v) } }
            )

            if (settings.protocol == PrinterProtocol.TSPL) {
                LabeledSlider(
                    label = "Độ đậm nhiệt",
                    value = settings.density,
                    valueRange = 1f..15f,
                    valueFormatter = { "$it/15" },
                    onValueCommit = { v -> onUpdateSettings { it.copy(density = v) } }
                )
                LabeledSlider(
                    label = "Tốc độ kéo giấy",
                    value = settings.speed,
                    valueRange = 1f..6f,
                    valueFormatter = { "$it/6" },
                    onValueCommit = { v -> onUpdateSettings { it.copy(speed = v) } }
                )
                SettingSwitchRow(
                    title = "Đảo bit màu đen/trắng",
                    checked = settings.invertTsplBits,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(invertTsplBits = v) } }
                )
            } else {
                SettingSwitchRow(
                    title = "Tự động cắt giấy sau khi in",
                    checked = settings.autoCutEscPos,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(autoCutEscPos = v) } }
                )
            }
        }
    }
}

@Composable
private fun SystemAndWebTab(
    webStateFlow: StateFlow<WebBrowserUiState>,
    settings: PrinterSettings,
    urlField: String,
    repoField: String,
    updateState: UpdateUiState,
    scrollState: androidx.compose.foundation.ScrollState,
    onUrlFieldChange: (String) -> Unit,
    onRepoFieldChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onWebBack: () -> Unit,
    onWebReload: () -> Unit,
    onWebHome: () -> Unit,
    onSaveAndOpenUrl: (String) -> Unit,
    onUpdateSettings: ((PrinterSettings) -> PrinterSettings) -> Unit,
    onCheckUpdates: (String) -> Unit,
    onOpenUpdateDialog: () -> Unit
) {
    val webState by webStateFlow.collectAsStateWithLifecycle()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SettingsSectionCard(
            title = "Phong cách & Xem trước mẫu",
            subtitle = settings.uiStyle.subtitle,
            icon = Icons.Outlined.Palette
        ) {
            val styles = AppUiStyle.entries
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                styles.forEach { style ->
                    val selected = settings.uiStyle == style
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onUpdateSettings { it.copy(uiStyle = style) } }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = style.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            LiveStylePreviewCard(
                previewStyle = settings.uiStyle,
                preset = settings.labelPreset
            )
        }

        SettingsSectionCard(
            title = "Điều hướng trang web",
            icon = Icons.Outlined.Language
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onWebBack(); onDismiss() },
                    enabled = webState.canGoBack,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Lùi", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { onWebReload(); onDismiss() },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Icon(Icons.Outlined.Refresh, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Tải lại", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { onWebHome(); onDismiss() },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Icon(Icons.Outlined.Home, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Chính", maxLines = 1)
                }
            }

            OutlinedTextField(
                value = urlField,
                onValueChange = onUrlFieldChange,
                label = { Text("Địa chỉ Web mặc định") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_url_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TextButton(
                    onClick = { onUrlFieldChange(PrinterSettings.DEFAULT_WEB_URL) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Mặc định")
                }
                Button(
                    onClick = { onSaveAndOpenUrl(urlField); onDismiss() },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Lưu & Mở")
                }
            }
        }

        SettingsSectionCard(
            title = "Cập nhật online · v${BuildConfig.VERSION_NAME}",
            icon = Icons.Outlined.SystemUpdate
        ) {
            OutlinedTextField(
                value = repoField,
                onValueChange = onRepoFieldChange,
                label = { Text("GitHub (owner/repo) hoặc link .json") },
                placeholder = { Text("vd: namanh/in-nhan-usb hoặc https://.../version.json") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("github_repo_input")
            )

            SettingSwitchRow(
                title = "Tự kiểm tra khi mở app",
                checked = settings.autoCheckUpdates,
                onCheckedChange = { v -> onUpdateSettings { it.copy(autoCheckUpdates = v) } }
            )

            if (!updateState.statusMessage.isNullOrBlank()) {
                Text(
                    text = updateState.statusMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (updateState.releaseInfo?.isNewer == true) {
                        EmeraldConnected
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            Button(
                onClick = { onCheckUpdates(repoField) },
                enabled = !updateState.isChecking,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("check_github_updates_button")
            ) {
                if (updateState.isChecking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Đang kiểm tra & cập nhật...")
                } else {
                    Icon(Icons.Outlined.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (updateState.releaseInfo?.isNewer == true) {
                            "Cập nhật ngay (${updateState.releaseInfo.tagName})"
                        } else {
                            "Cập nhật"
                        }
                    )
                }
            }

            val existingInfo = updateState.releaseInfo
            if (existingInfo != null && !existingInfo.isNewer && (existingInfo.apkDownloadUrl ?: existingInfo.htmlUrl).isNotBlank()) {
                TextButton(
                    onClick = onOpenUpdateDialog,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Tải lại bản ${existingInfo.tagName} thủ công")
                }
            }
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Int,
    valueRange: ClosedFloatingPointRange<Float>,
    valueFormatter: (Int) -> String = { "$it" },
    onValueCommit: (Int) -> Unit
) {
    var localFloat by remember(value) { mutableFloatStateOf(value.toFloat()) }
    val displayInt = localFloat.roundToInt()

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Text(
                    text = valueFormatter(displayInt),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
        Slider(
            value = localFloat,
            onValueChange = { localFloat = it },
            onValueChangeFinished = {
                val committed = localFloat.roundToInt()
                if (committed != value) {
                    onValueCommit(committed)
                }
            },
            valueRange = valueRange
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun CleanDeviceRow(
    title: String,
    subtitle: String,
    badge: String?,
    isSelected: Boolean,
    isReady: Boolean,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val borderColor = when {
        isSelected && isReady -> EmeraldConnected
        isSelected -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        else MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        if (isReady) EmeraldConnected.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.surfaceVariant
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isReady) Icons.Outlined.CheckCircle else icon,
                    contentDescription = null,
                    tint = if (isReady) EmeraldConnected else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (badge != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isReady) EmeraldConnected.copy(alpha = 0.16f)
                    else MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isReady) EmeraldConnected else MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}
