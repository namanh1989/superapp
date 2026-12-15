package com.example.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.printer.AppUiStyle
import com.example.printer.LabelPreset
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CyanBright
import com.example.ui.theme.CyanDeep
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldConnected
import com.example.ui.theme.ExpressOrange
import com.example.ui.theme.ExpressOrangeBright
import com.example.ui.theme.ExpressOrangeDeep
import com.example.ui.theme.LocalAppUiStyle
import com.example.ui.theme.SumsElectricCyan
import com.example.ui.theme.SumsIndigo
import com.example.ui.theme.colorSchemeForStyle

@Composable
fun PulsingStatusDot(
    color: Color,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.size(16.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isActive) {
            val transition = rememberInfiniteTransition(label = "usb_pulse")
            val pulseScaleState = transition.animateFloat(
                initialValue = 1f,
                targetValue = 1.9f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1300, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "pulse_scale"
            )
            val pulseAlphaState = transition.animateFloat(
                initialValue = 0.45f,
                targetValue = 0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1300, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "pulse_alpha"
            )
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .graphicsLayer {
                        val s = pulseScaleState.value
                        scaleX = s
                        scaleY = s
                        alpha = pulseAlphaState.value
                    }
                    .background(color, CircleShape)
            )
        }
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
    }
}

/**
 * Sums Labs-inspired node-and-edge propagation graph connecting Web -> 1-Bit -> Active Printer.
 */
@Composable
fun PropagationFlowBar(
    targetNodeLabel: String,
    isReady: Boolean,
    isBursting: Boolean,
    modifier: Modifier = Modifier,
    middleNodeLabel: String = "1-BIT",
    accentOverride: Color? = null
) {
    val uiStyle = LocalAppUiStyle.current
    val activeColor = accentOverride ?: when (uiStyle) {
        AppUiStyle.SUMS_LABS -> if (isReady) SumsElectricCyan else AmberWarning
        AppUiStyle.EXPRESS -> if (isReady) ExpressOrangeBright else AmberWarning
        AppUiStyle.GLASS -> if (isReady) CyanBright else AmberWarning
        AppUiStyle.MONO -> if (isReady) EmeraldConnected else AmberWarning
    }
    val secondaryAccent = accentOverride ?: when (uiStyle) {
        AppUiStyle.SUMS_LABS -> SumsIndigo
        AppUiStyle.EXPRESS -> ExpressOrange
        AppUiStyle.GLASS -> CyanPrimary
        AppUiStyle.MONO -> MaterialTheme.colorScheme.primary
    }

    val isAnimating = isReady || isBursting
    val progressState = if (isAnimating) {
        val duration = if (isBursting) 650 else 1900
        val inf = rememberInfiniteTransition(label = "propagation_flow")
        inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = duration, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "particle_t"
        )
    } else {
        null
    }

    val targetColor = if (isReady) EmeraldConnected else AmberWarning

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f),
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (isReady) activeColor.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(12.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PropagationNodePill(label = "WEB", dotColor = secondaryAccent)

            PropagationEdgeCanvas(
                progressProvider = { progressState?.value ?: 0f },
                isActive = isAnimating,
                startColor = secondaryAccent,
                endColor = activeColor,
                modifier = Modifier
                    .weight(1f)
                    .height(14.dp)
            )

            PropagationNodePill(label = middleNodeLabel, dotColor = activeColor)

            PropagationEdgeCanvas(
                progressProvider = { ((progressState?.value ?: 0f) + 0.5f) % 1f },
                isActive = isAnimating,
                startColor = activeColor,
                endColor = targetColor,
                modifier = Modifier
                    .weight(1f)
                    .height(14.dp)
            )

            PropagationNodePill(
                label = targetNodeLabel,
                dotColor = targetColor
            )
        }
    }
}

@Composable
private fun PropagationNodePill(
    label: String,
    dotColor: Color
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
        modifier = Modifier.border(
            width = 1.dp,
            color = dotColor.copy(alpha = 0.45f),
            shape = RoundedCornerShape(8.dp)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PropagationEdgeCanvas(
    progressProvider: () -> Float,
    isActive: Boolean,
    startColor: Color,
    endColor: Color,
    modifier: Modifier = Modifier
) {
    val mutedColor = MaterialTheme.colorScheme.outline
    val mutedLineColor = remember(mutedColor) { mutedColor.copy(alpha = 0.7f) }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f) }
    val activeBrush = remember(startColor, endColor) {
        Brush.horizontalGradient(listOf(startColor.copy(alpha = 0.55f), endColor.copy(alpha = 0.85f)))
    }
    val glowColor = remember(endColor) { endColor.copy(alpha = 0.28f) }

    Canvas(modifier = modifier) {
        val y = size.height / 2f
        val start = Offset(0f, y)
        val end = Offset(size.width, y)

        drawLine(
            color = mutedLineColor,
            start = start,
            end = end,
            strokeWidth = 1.4.dp.toPx(),
            pathEffect = dashEffect
        )

        if (isActive) {
            drawLine(
                brush = activeBrush,
                start = start,
                end = end,
                strokeWidth = 1.6.dp.toPx()
            )
            val px = size.width * progressProvider()
            drawCircle(
                color = glowColor,
                radius = 5.5.dp.toPx(),
                center = Offset(px, y)
            )
            drawCircle(
                color = endColor,
                radius = 2.6.dp.toPx(),
                center = Offset(px, y)
            )
        }
    }
}

@Composable
fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val uiStyle = LocalAppUiStyle.current
    val corner = when (uiStyle) {
        AppUiStyle.SUMS_LABS -> 14.dp
        AppUiStyle.EXPRESS -> 16.dp
        AppUiStyle.GLASS -> 22.dp
        AppUiStyle.MONO -> 10.dp
    }
    val containerColor = when (uiStyle) {
        AppUiStyle.SUMS_LABS -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        AppUiStyle.EXPRESS -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        AppUiStyle.GLASS -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
        AppUiStyle.MONO -> MaterialTheme.colorScheme.surface
    }
    val borderColor = when (uiStyle) {
        AppUiStyle.SUMS_LABS -> MaterialTheme.colorScheme.outline.copy(alpha = 0.95f)
        AppUiStyle.EXPRESS -> MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)
        AppUiStyle.GLASS -> MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
        AppUiStyle.MONO -> MaterialTheme.colorScheme.outline
    }

    Surface(
        shape = RoundedCornerShape(corner),
        color = containerColor,
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(corner)
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(if (uiStyle == AppUiStyle.MONO) 6.dp else 10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            content()
        }
    }
}

/**
 * Tactile thermal-paper preview stage adapting visually to Sums Labs, Express, Glass, or Mono style,
 * with animated thermal laser sweep during printing.
 */
@Composable
fun ThermalPreviewStage(
    modifier: Modifier = Modifier,
    isPrinting: Boolean = false,
    content: @Composable () -> Unit
) {
    val uiStyle = LocalAppUiStyle.current
    val bgTop = MaterialTheme.colorScheme.surfaceVariant
    val bgBottom = MaterialTheme.colorScheme.background
    val outlineColor = MaterialTheme.colorScheme.outline
    val gridColor = remember(outlineColor, uiStyle) {
        outlineColor.copy(alpha = if (uiStyle == AppUiStyle.MONO) 0.45f else 0.4f)
    }
    val scanColor = remember(uiStyle) {
        when (uiStyle) {
            AppUiStyle.SUMS_LABS -> SumsElectricCyan.copy(alpha = 0.9f)
            AppUiStyle.EXPRESS -> ExpressOrangeBright.copy(alpha = 0.9f)
            AppUiStyle.GLASS -> CyanBright.copy(alpha = 0.9f)
            AppUiStyle.MONO -> EmeraldConnected.copy(alpha = 0.9f)
        }
    }

    val scanProgressState = if (isPrinting) {
        val inf = rememberInfiniteTransition(label = "thermal_scan")
        inf.animateFloat(
            initialValue = 0.08f,
            targetValue = 0.92f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "scan_y"
        )
    } else {
        null
    }

    val corner = when (uiStyle) {
        AppUiStyle.SUMS_LABS -> 16.dp
        AppUiStyle.EXPRESS -> 18.dp
        AppUiStyle.GLASS -> 22.dp
        AppUiStyle.MONO -> 10.dp
    }
    val stageBrush = remember(uiStyle, bgTop, bgBottom) {
        when (uiStyle) {
            AppUiStyle.MONO -> Brush.verticalGradient(listOf(bgBottom, bgBottom))
            AppUiStyle.SUMS_LABS -> Brush.radialGradient(
                colors = listOf(SumsIndigo.copy(alpha = 0.22f), bgBottom)
            )
            else -> Brush.verticalGradient(listOf(bgTop, bgBottom))
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(corner))
            .background(stageBrush)
            .border(
                width = 1.dp,
                color = outlineColor.copy(alpha = 0.85f),
                shape = RoundedCornerShape(corner)
            ),
        contentAlignment = Alignment.Center
    ) {
        // Static grid/ticks cached via drawWithCache so printing animations never rerun grid loops
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(1.dp)
                .drawWithCache {
                    onDrawBehind {
                        if (uiStyle == AppUiStyle.GLASS) {
                            val tickStep = 8.dp.toPx()
                            val strokeW = 1.dp.toPx()
                            val tallTick = 9.dp.toPx()
                            val shortTick = 5.dp.toPx()
                            var x = tickStep
                            var idx = 0
                            while (x < size.width - tickStep) {
                                val tickH = if (idx % 5 == 0) tallTick else shortTick
                                drawLine(
                                    color = gridColor,
                                    start = Offset(x, 0f),
                                    end = Offset(x, tickH),
                                    strokeWidth = strokeW
                                )
                                x += tickStep
                                idx++
                            }
                        } else if (uiStyle == AppUiStyle.EXPRESS || uiStyle == AppUiStyle.SUMS_LABS) {
                            val step = 18.dp.toPx()
                            val dotRadius = 1.1.dp.toPx()
                            var x = step
                            while (x < size.width) {
                                var y = step
                                while (y < size.height) {
                                    drawCircle(
                                        color = gridColor,
                                        radius = dotRadius,
                                        center = Offset(x, y)
                                    )
                                    y += step
                                }
                                x += step
                            }
                        }
                    }
                }
        )

        if (scanProgressState != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(1.dp)
                    .drawBehind {
                        val y = size.height * scanProgressState.value
                        val pad = 12.dp.toPx()
                        drawLine(
                            color = scanColor,
                            start = Offset(pad, y),
                            end = Offset(size.width - pad, y),
                            strokeWidth = 2.5.dp.toPx()
                        )
                    }
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}

@Composable
fun SerratedLabelCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SerratedEdge(isTop = true)
        Box(
            modifier = Modifier
                .background(Color.White)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
        SerratedEdge(isTop = false)
    }
}

@Composable
private fun SerratedEdge(isTop: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .size(height = 7.dp, width = 200.dp)
            .drawWithCache {
                val toothW = 10.dp.toPx()
                val h = size.height
                val count = (size.width / toothW).toInt().coerceAtLeast(1)
                val actualToothW = size.width / count
                val path = Path().apply {
                    if (isTop) {
                        moveTo(0f, h)
                        for (i in 0 until count) {
                            val startX = i * actualToothW
                            lineTo(startX + actualToothW / 2f, 0f)
                            lineTo(startX + actualToothW, h)
                        }
                        close()
                    } else {
                        moveTo(0f, 0f)
                        for (i in 0 until count) {
                            val startX = i * actualToothW
                            lineTo(startX + actualToothW / 2f, h)
                            lineTo(startX + actualToothW, 0f)
                        }
                        close()
                    }
                }
                onDrawBehind {
                    drawPath(path = path, color = Color.White)
                }
            }
    )
}

/**
 * Interactive live preview card inside Settings so the user can visually compare Sums Labs, Express, Glass, and Mono styles.
 */
@Composable
fun LiveStylePreviewCard(
    previewStyle: AppUiStyle,
    preset: LabelPreset,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val scheme = colorSchemeForStyle(previewStyle, isDark)
    val bgColor by animateColorAsState(scheme.background, tween(200), label = "preview_bg")
    val borderColor by animateColorAsState(scheme.outline, tween(200), label = "preview_border")
    val corner = when (previewStyle) {
        AppUiStyle.SUMS_LABS -> 14.dp
        AppUiStyle.EXPRESS -> 14.dp
        AppUiStyle.GLASS -> 18.dp
        AppUiStyle.MONO -> 8.dp
    }

    val buttonBrush = when (previewStyle) {
        AppUiStyle.SUMS_LABS -> Brush.horizontalGradient(listOf(SumsElectricCyan, SumsIndigo))
        AppUiStyle.EXPRESS -> Brush.horizontalGradient(listOf(ExpressOrange, ExpressOrangeDeep))
        AppUiStyle.GLASS -> Brush.horizontalGradient(listOf(CyanPrimary, CyanDeep))
        AppUiStyle.MONO -> Brush.horizontalGradient(listOf(scheme.primary, scheme.primary))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(corner))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(corner))
            .padding(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = scheme.primaryContainer
                ) {
                    Text(
                        text = "${preset.title.replace(" ", "")} · ${previewStyle.title}",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(EmeraldConnected)
                    )
                    Text(
                        text = "Sẵn sàng",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldConnected
                    )
                }
            }

            if (previewStyle == AppUiStyle.SUMS_LABS) {
                PropagationFlowBar(
                    targetNodeLabel = "XPRINTER",
                    isReady = true,
                    isBursting = false,
                    accentOverride = SumsElectricCyan
                )
            }

            // Mini shipping label mockup
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = Color.White,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, borderColor.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "EXPRESS #VN-8042",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF111827),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "2.4 KG",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF4B5563)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val widths = listOf(4, 2, 6, 2, 3, 5, 2, 4, 2, 6, 3, 2, 5, 2, 4, 3, 6, 2, 4)
                        widths.forEach { w ->
                            Box(
                                modifier = Modifier
                                    .width(w.dp)
                                    .height(16.dp)
                                    .background(Color(0xFF111827))
                            )
                        }
                    }
                }
            }

            // Mini primary "IN" button preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .clip(RoundedCornerShape(if (previewStyle == AppUiStyle.MONO) 6.dp else 12.dp))
                    .background(buttonBrush),
                contentAlignment = Alignment.Center
            ) {
                val buttonTextColor = if (previewStyle == AppUiStyle.SUMS_LABS) Color.White else scheme.onPrimary
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Print,
                        contentDescription = null,
                        tint = buttonTextColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "IN",
                        style = MaterialTheme.typography.labelLarge,
                        color = buttonTextColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
