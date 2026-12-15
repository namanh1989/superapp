package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cable
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.printer.DitherMode
import com.example.printer.GitHubReleaseInfo
import com.example.printer.LabelPreset
import com.example.printer.PrintPreviewUiState
import com.example.printer.PrinterProtocol
import com.example.printer.PrinterSettings
import com.example.printer.UpdateUiState
import com.example.printer.UsbPrinterDeviceInfo
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldConnected
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsbPrinterSheet(
    devices: List<UsbPrinterDeviceInfo>,
    selectedDeviceId: Int?,
    usbLog: String,
    settings: PrinterSettings,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onSelectOrAuthorize: (Int) -> Unit,
    onTestPrint: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Máy In Nhiệt USB",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Giao thức: ${settings.protocol.label} · ${settings.labelPreset.title}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("usb_refresh_button")
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Quét lại USB")
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = usbLog,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            if (devices.isEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Cable,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "Chưa thấy máy in Xprinter qua USB",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "1. Cắm đầu USB máy in vào điện thoại qua cáp OTG.\n2. Bật nguồn Xprinter và bật chế độ OTG trong Cài đặt Android (nếu máy yêu cầu).\n3. Chạm Quét lại USB hoặc đồng ý hộp thoại cấp quyền.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                devices.forEach { dev ->
                    val isSelected = dev.deviceId == selectedDeviceId
                    val borderColor = when {
                        isSelected && dev.hasPermission -> EmeraldConnected
                        isSelected -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.outline
                    }
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.5.dp, borderColor, MaterialTheme.shapes.medium)
                            .clip(MaterialTheme.shapes.medium)
                            .clickable { onSelectOrAuthorize(dev.deviceId) }
                            .testTag("usb_device_card_${dev.deviceId}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (dev.hasPermission) EmeraldConnected.copy(alpha = 0.15f)
                                        else AmberWarning.copy(alpha = 0.16f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (dev.hasPermission) Icons.Outlined.CheckCircle else Icons.Outlined.Usb,
                                    contentDescription = null,
                                    tint = if (dev.hasPermission) EmeraldConnected else AmberWarning
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = dev.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = dev.hexIds + if (dev.isLikelyPrinter) " · Máy in" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (dev.hasPermission) {
                                        "Đã cấp quyền · Sẵn sàng in"
                                    } else {
                                        "Chạm để cấp quyền USB"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (dev.hasPermission) EmeraldConnected else AmberWarning,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenSettings()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("usb_sheet_settings_btn")
                ) {
                    Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Cấu hình")
                }

                Button(
                    onClick = onTestPrint,
                    enabled = devices.any { it.hasPermission },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("test_print_button")
                ) {
                    Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("In Thử")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrintPreviewSheet(
    previewState: PrintPreviewUiState,
    settings: PrinterSettings,
    activeDevice: UsbPrinterDeviceInfo?,
    onDismiss: () -> Unit,
    onCopiesChange: (Int) -> Unit,
    onUpdateSettings: ((PrinterSettings) -> PrinterSettings) -> Unit,
    onPrintClick: () -> Unit,
    onConnectUsbClick: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Xem Trước Nhãn Nhiệt",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "${previewState.sourceLabel} · ${settings.labelPreset.title}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = settings.protocol.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            // Thermal paper WYSIWYG frame
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 300.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                val bw = previewState.monochromePreview
                if (previewState.isPreparingPreview && bw == null) {
                    CircularProgressIndicator()
                } else if (bw != null) {
                    Image(
                        bitmap = bw.asImageBitmap(),
                        contentDescription = "Bản xem trước nhãn đen trắng",
                        contentScale = ContentScale.Fit,
                        filterQuality = FilterQuality.None,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 270.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White)
                            .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(6.dp))
                    )
                }
            }

            // Quick paper size selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LabelPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = settings.labelPreset == preset,
                        onClick = { onUpdateSettings { it.copy(labelPreset = preset) } },
                        label = { Text(preset.title.substringBefore(" (")) }
                    )
                }
            }

            // Quick monochrome tuning
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilterChip(
                    selected = settings.autoTrimWhitespace,
                    onClick = {
                        onUpdateSettings { it.copy(autoTrimWhitespace = !it.autoTrimWhitespace) }
                    },
                    leadingIcon = { Icon(Icons.Outlined.ContentCut, null, Modifier.size(16.dp)) },
                    label = { Text("Cắt viền trắng") }
                )
                FilterChip(
                    selected = settings.ditherMode == DitherMode.THRESHOLD,
                    onClick = {
                        val next = if (settings.ditherMode == DitherMode.THRESHOLD) {
                            DitherMode.FLOYD_STEINBERG
                        } else {
                            DitherMode.THRESHOLD
                        }
                        onUpdateSettings { it.copy(ditherMode = next) }
                    },
                    label = {
                        Text(
                            if (settings.ditherMode == DitherMode.THRESHOLD) "Sắc nét (QR/Mã)" else "Mịn (Ảnh)"
                        )
                    }
                )
            }

            // Copies stepper + USB status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Số lượng bản in", style = MaterialTheme.typography.titleSmall)
                    val usbReady = activeDevice != null && activeDevice.hasPermission
                    Text(
                        text = if (usbReady) "USB: ${activeDevice!!.displayName}" else "Chưa kết nối máy in USB",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (usbReady) EmeraldConnected else AmberWarning
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onCopiesChange(-1) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Text("-", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "${previewState.copies}",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    OutlinedButton(
                        onClick = { onCopiesChange(1) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Text("+", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }

            val isUsbReady = activeDevice != null && activeDevice.hasPermission
            if (!isUsbReady) {
                OutlinedButton(
                    onClick = onConnectUsbClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = AmberWarning)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (activeDevice == null) "Cắm cáp USB & chọn máy in Xprinter"
                        else "Cấp quyền USB cho ${activeDevice.displayName}"
                    )
                }
            }

            Button(
                onClick = onPrintClick,
                enabled = !previewState.isPrinting && previewState.monochromePreview != null && isUsbReady,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_usb_print_button")
            ) {
                if (previewState.isPrinting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Đang gửi lệnh tới Xprinter...")
                } else {
                    Icon(Icons.Outlined.Print, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("In Trực Tiếp Qua USB (${previewState.copies} bản)")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrinterSettingsSheet(
    settings: PrinterSettings,
    updateState: UpdateUiState,
    onDismiss: () -> Unit,
    onUpdateSettings: ((PrinterSettings) -> PrinterSettings) -> Unit,
    onSaveAndOpenUrl: (String) -> Unit,
    onCheckUpdates: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var urlField by remember(settings.webUrl) { mutableStateOf(settings.webUrl) }
    var repoField by remember(settings.githubRepo) { mutableStateOf(settings.githubRepo) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Cài Đặt Máy In & Web", style = MaterialTheme.typography.headlineSmall)

            OutlinedTextField(
                value = urlField,
                onValueChange = { urlField = it },
                label = { Text("Link Web mặc định") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_url_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TextButton(
                    onClick = { urlField = PrinterSettings.DEFAULT_WEB_URL },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Mặc định SuperApp")
                }
                Button(
                    onClick = {
                        onSaveAndOpenUrl(urlField)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Lưu & Mở Web")
                }
            }

            HorizontalDivider()

            Text("Giao thức máy in Xprinter", style = MaterialTheme.typography.titleSmall)
            PrinterProtocol.entries.forEach { proto ->
                val selected = settings.protocol == proto
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            shape = MaterialTheme.shapes.small
                        )
                        .clip(MaterialTheme.shapes.small)
                        .clickable { onUpdateSettings { it.copy(protocol = proto) } }
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(proto.label, style = MaterialTheme.typography.titleSmall)
                        Text(
                            proto.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Text("Ngưỡng tương phản đen/trắng (${settings.threshold})", style = MaterialTheme.typography.titleSmall)
            Slider(
                value = settings.threshold.toFloat(),
                onValueChange = { v -> onUpdateSettings { it.copy(threshold = v.roundToInt()) } },
                valueRange = 80f..220f
            )

            if (settings.protocol == PrinterProtocol.TSPL) {
                Text("Độ đậm nhiệt TSPL (Density: ${settings.density}/15)", style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = settings.density.toFloat(),
                    onValueChange = { v -> onUpdateSettings { it.copy(density = v.roundToInt()) } },
                    valueRange = 1f..15f
                )

                Text("Tốc độ in TSPL (Speed: ${settings.speed})", style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = settings.speed.toFloat(),
                    onValueChange = { v -> onUpdateSettings { it.copy(speed = v.roundToInt()) } },
                    valueRange = 1f..6f
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Đảo bit màu đen/trắng (TSPL)", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Bật nếu máy Xprinter của bạn in bị đảo nền đen",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.invertTsplBits,
                        onCheckedChange = { checked ->
                            onUpdateSettings { it.copy(invertTsplBits = checked) }
                        }
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tự động cắt giấy sau khi in", style = MaterialTheme.typography.titleSmall)
                    Switch(
                        checked = settings.autoCutEscPos,
                        onCheckedChange = { checked ->
                            onUpdateSettings { it.copy(autoCutEscPos = checked) }
                        }
                    )
                }
            }

            HorizontalDivider()

            Text("Cập nhật qua GitHub Releases", style = MaterialTheme.typography.titleSmall)
            Text(
                text = "Phiên bản hiện tại: v${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE})",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = repoField,
                onValueChange = { repoField = it },
                label = { Text("GitHub Repo (owner/repo hoặc URL)") },
                placeholder = { Text("vd: namanh/in-nhan-usb") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("github_repo_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Tự kiểm tra khi mở app", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = settings.autoCheckUpdates,
                    onCheckedChange = { checked ->
                        onUpdateSettings { it.copy(autoCheckUpdates = checked) }
                    }
                )
            }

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
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("check_github_updates_button")
            ) {
                if (updateState.isChecking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Đang kiểm tra GitHub...")
                } else {
                    Icon(Icons.Outlined.SystemUpdate, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Kiểm tra bản cập nhật")
                }
            }
        }
    }
}

@Composable
fun UpdateAvailableDialog(
    release: GitHubReleaseInfo,
    onDismiss: () -> Unit,
    onOpenDownload: (String) -> Unit
) {
    val targetUrl = release.apkDownloadUrl ?: release.htmlUrl
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text("Có bản cập nhật mới ${release.tagName}")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Phiên bản hiện tại: v${BuildConfig.VERSION_NAME} → Mới: ${release.tagName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                if (release.releaseNotes.isNotBlank()) {
                    Text(
                        text = release.releaseNotes,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .heightIn(max = 200.dp)
                            .verticalScroll(rememberScrollState())
                    )
                } else {
                    Text(
                        text = "Bấm Tải bản mới để mở trình duyệt tải file APK từ GitHub Releases và cài đè lên ứng dụng.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onOpenDownload(targetUrl) },
                modifier = Modifier.testTag("download_update_button")
            ) {
                Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (release.apkDownloadUrl != null) "Tải APK mới" else "Mở GitHub Release")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Để sau")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickToolsSheet(
    onDismiss: () -> Unit,
    onPickPhoto: () -> Unit,
    onCreateCustomLabel: (title: String, subtitle: String, code: String, note: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf("ĐƠN GIAO HÀNG") }
    var subtitle by remember { mutableStateOf("Người nhận: Khách hàng") }
    var code by remember { mutableStateOf("XP-20261215-01") }
    var note by remember { mutableStateOf("COD: 250.000đ · Hàng dễ vỡ") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("In Ảnh Hoặc Tạo Nhãn Nhanh", style = MaterialTheme.typography.headlineSmall)

            OutlinedButton(
                onClick = {
                    onDismiss()
                    onPickPhoto()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("pick_image_print_button")
            ) {
                Icon(Icons.Outlined.Image, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Chọn ảnh nhãn / mã vận đơn từ điện thoại")
            }

            HorizontalDivider()

            Text("Tạo nhanh tem mã vạch", style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Tiêu đề nhãn") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = subtitle,
                onValueChange = { subtitle = it },
                label = { Text("Thông tin phụ") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = code,
                onValueChange = { code = it },
                label = { Text("Mã vạch / Mã đơn") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Ghi chú") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    onDismiss()
                    onCreateCustomLabel(title, subtitle, code, note)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("generate_quick_label_button")
            ) {
                Icon(Icons.Outlined.QrCode2, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Xem trước & In tem này")
            }
        }
    }
}
