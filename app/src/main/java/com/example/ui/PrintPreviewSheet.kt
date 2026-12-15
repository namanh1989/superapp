package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.printer.AppUiStyle
import com.example.printer.GitHubReleaseInfo
import com.example.printer.PrintPreviewUiState
import com.example.printer.PrinterSettings
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanDeep
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldConnected
import com.example.ui.theme.ExpressOrange
import com.example.ui.theme.ExpressOrangeDeep
import com.example.ui.theme.LocalAppUiStyle
import com.example.ui.theme.SumsElectricCyan
import com.example.ui.theme.SumsIndigo

/**
 * Minimal 1-button print confirmation popup triggered when printing from the web app.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrintPreviewSheet(
    previewState: PrintPreviewUiState,
    settings: PrinterSettings,
    printerSummary: String,
    isPrinterReady: Boolean,
    onDismiss: () -> Unit,
    onPrintClick: () -> Unit
) {
    val uiStyle = LocalAppUiStyle.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val buttonRadius = if (uiStyle == AppUiStyle.MONO) 10.dp else 16.dp
    val buttonBrush = when (uiStyle) {
        AppUiStyle.SUMS_LABS -> Brush.horizontalGradient(listOf(SumsElectricCyan, SumsIndigo))
        AppUiStyle.EXPRESS -> Brush.horizontalGradient(listOf(ExpressOrange, ExpressOrangeDeep))
        AppUiStyle.GLASS -> Brush.horizontalGradient(listOf(CyanPrimary, CyanDeep))
        AppUiStyle.MONO -> Brush.horizontalGradient(
            listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary)
        )
    }
    val buttonContentColor = if (uiStyle == AppUiStyle.SUMS_LABS) Color.White else MaterialTheme.colorScheme.onPrimary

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
            val maxPreviewHeight = if (maxHeight < 620.dp) 200.dp else 280.dp

            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = if (isCompact) 14.dp else 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "${settings.labelPreset.title.replace(" ", "")} · ${settings.protocol.name}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (isPrinterReady) EmeraldConnected else AmberWarning)
                            )
                        }
                        Text(
                            text = printerSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isPrinterReady) EmeraldConnected else AmberWarning,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Đóng")
                    }
                }

                if (uiStyle == AppUiStyle.SUMS_LABS) {
                    val targetNode = when {
                        printerSummary.startsWith("USB") -> "USB"
                        printerSummary.startsWith("BT") -> "BT"
                        else -> "MÁY IN"
                    }
                    PropagationFlowBar(
                        targetNodeLabel = targetNode,
                        isReady = isPrinterReady,
                        isBursting = previewState.isPrinting
                    )
                }

                ThermalPreviewStage(isPrinting = previewState.isPrinting) {
                    AnimatedContent(
                        targetState = previewState.monochromePreview,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                        label = "label_preview_transition"
                    ) { bw ->
                        if (bw == null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(strokeWidth = 2.5.dp)
                            }
                        } else {
                            SerratedLabelCard(modifier = Modifier.widthIn(max = 320.dp)) {
                                Image(
                                    bitmap = bw.asImageBitmap(),
                                    contentDescription = "Xem trước nhãn",
                                    contentScale = ContentScale.Fit,
                                    filterQuality = FilterQuality.None,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = maxPreviewHeight)
                                )
                            }
                        }
                    }
                }

                // Single primary "IN" button
                Button(
                    onClick = onPrintClick,
                    enabled = !previewState.isPrinting && previewState.monochromePreview != null,
                    shape = RoundedCornerShape(buttonRadius),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        contentColor = buttonContentColor,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(RoundedCornerShape(buttonRadius))
                        .then(
                            if (!previewState.isPrinting && previewState.monochromePreview != null) {
                                Modifier.background(buttonBrush)
                            } else {
                                Modifier
                            }
                        )
                        .testTag("confirm_usb_print_button")
                ) {
                    if (previewState.isPrinting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Đang in...", style = MaterialTheme.typography.titleMedium)
                    } else {
                        Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "IN",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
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
                    text = "Hiện tại: v${BuildConfig.VERSION_NAME} → Mới: ${release.tagName}",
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
                        text = "Bấm Tải APK mới để mở trình duyệt tải tệp cài đặt từ GitHub Releases.",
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
