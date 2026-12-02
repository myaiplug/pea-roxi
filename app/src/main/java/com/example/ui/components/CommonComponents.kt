package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.RotationStrategy

/**
 * Converted Country Code (e.g. "US") to Flag Emoji.
 * Uses offline UTF-16 regional indicator math.
 */
fun getFlagEmoji(countryCode: String): String {
    val cleanCode = countryCode.trim().uppercase()
    if (cleanCode.length != 2 || cleanCode == "UN") return "🌐"
    return try {
        val firstChar = Character.codePointAt(cleanCode, 0) - 0x41 + 0x1F1E6
        val secondChar = Character.codePointAt(cleanCode, 1) - 0x41 + 0x1F1E6
        String(Character.toChars(firstChar)) + String(Character.toChars(secondChar))
    } catch (e: Exception) {
        "🌐"
    }
}

/**
 * Animated Circular Success Rate Chart with glowing inner content.
 */
@Composable
fun SuccessRateCircle(
    successRate: Float, // 0.0f to 1.0f
    checkedCount: Int,
    workingCount: Int,
    size: Dp = 150.dp,
    strokeWidth: Dp = 10.dp
) {
    val animatedProgress by animateFloatAsState(
        targetValue = successRate.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 800),
        label = "successRateProgress"
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val successColor = Color(0xFF10B981) // emerald-500
    val trackColor = Color(0xFFF1F5F9) // slate-100

    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidthPx = strokeWidth.toPx()
            val arcSize = Size(this.size.width - strokeWidthPx, this.size.height - strokeWidthPx)
            val offset = Offset(strokeWidthPx / 2, strokeWidthPx / 2)

            // 1. Draw Background Track
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = offset,
                size = arcSize,
                style = Stroke(width = strokeWidthPx)
            )

            // 2. Draw Success Progress Arc
            val sweepAngle = animatedProgress * 360f
            if (sweepAngle > 0f) {
                drawArc(
                    brush = Brush.linearGradient(
                        colors = listOf(successColor, primaryColor)
                    ),
                    startAngle = -90f,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = offset,
                    size = arcSize,
                    style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round)
                )
            }
        }

        // Inner stats
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "${(successRate * 100).toInt()}%",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 30.sp,
                    letterSpacing = (-1).sp
                ),
                color = if (workingCount > 0) primaryColor else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "SUCCESS RATE",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    fontSize = 9.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "$workingCount active",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = successColor
            )
        }
    }
}

/**
 * Custom color-coded protocol badge.
 */
@Composable
fun ProtocolBadge(protocol: String) {
    val (backgroundColor, textColor) = when (protocol.uppercase()) {
        "HTTP" -> Color(0xFFEFF6FF) to Color(0xFF2563EB) // bg-blue-50 text-blue-600
        "SOCKS4" -> Color(0xFFEEF2FF) to Color(0xFF4F46E5) // bg-indigo-50 text-indigo-600
        "SOCKS5" -> Color(0xFFECFDF5) to Color(0xFF059669) // bg-emerald-50 text-emerald-600
        else -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    }

    Box(
        modifier = Modifier
            .background(backgroundColor, shape = RoundedCornerShape(6.dp))
            .border(1.dp, textColor.copy(alpha = 0.15f), shape = RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = protocol.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                letterSpacing = 0.5.sp
            ),
            color = textColor
        )
    }
}

/**
 * Custom color-coded anonymity badge.
 */
@Composable
fun AnonymityBadge(anonymity: String) {
    val (backgroundColor, textColor) = when (anonymity.uppercase()) {
        "ELITE" -> Color(0xFFF5F3FF) to Color(0xFF7C3AED) // bg-purple-50 text-purple-600
        "ANONYMOUS" -> Color(0xFFFEF3C7) to Color(0xFFD97706) // bg-amber-50 text-amber-600
        else -> Color(0xFFF1F5F9) to Color(0xFF475569) // bg-slate-100 text-slate-600
    }

    Box(
        modifier = Modifier
            .background(backgroundColor, shape = RoundedCornerShape(12.dp))
            .border(1.dp, textColor.copy(alpha = 0.15f), shape = RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 2.dp)
    ) {
        Text(
            text = anonymity.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp
            ),
            color = textColor
        )
    }
}

/**
 * Custom color-coded Latency chip.
 */
@Composable
fun LatencyBadge(latencyMs: Long) {
    val (color, text) = when {
        latencyMs < 0 -> Color(0xFFEF4444) to "Timed Out" // red-500
        latencyMs < 100 -> Color(0xFF10B981) to "${latencyMs}ms" // emerald-500
        latencyMs < 300 -> Color(0xFF3B82F6) to "${latencyMs}ms" // blue-500
        latencyMs < 1000 -> Color(0xFFF59E0B) to "${latencyMs}ms" // amber-500
        else -> Color(0xFFF97316) to "${latencyMs}ms" // orange-500
    }

    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(color, shape = CircleShape)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Custom dynamic rating badge from 0 to 100.
 */
@Composable
fun QualityScoreBadge(score: Int) {
    val color = when {
        score >= 80 -> Color(0xFF059669) // Emerald-600
        score >= 50 -> Color(0xFFD97706) // Amber-600
        score >= 20 -> Color(0xFFE59866) // Orange
        else -> Color(0xFFDC2626) // Red-600
    }

    val bgColor = when {
        score >= 80 -> Color(0xFFECFDF5)
        score >= 50 -> Color(0xFFFEF3C7)
        score >= 20 -> Color(0xFFFFF7ED)
        else -> Color(0xFFFEF2F2)
    }

    Box(
        modifier = Modifier
            .background(bgColor, shape = RoundedCornerShape(8.dp))
            .border(1.dp, color.copy(alpha = 0.15f), shape = RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = score.toString(),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                ),
                color = color
            )
            Text(
                text = "SCORE",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                ),
                color = color.copy(alpha = 0.7f)
            )
        }
    }
}

/**
 * Custom color-coded Success Rate chip for individual proxies.
 */
@Composable
fun SuccessRateBadge(successRate: Int) {
    if (successRate < 0) {
        Box(
            modifier = Modifier
                .background(Color(0xFFF1F5F9), shape = RoundedCornerShape(8.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                text = "--",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 9.sp
                ),
                color = Color(0xFF64748B)
            )
        }
        return
    }

    val (color, bgColor) = when {
        successRate >= 90 -> Color(0xFF059669) to Color(0xFFECFDF5)
        successRate >= 70 -> Color(0xFF3B82F6) to Color(0xFFEFF6FF)
        successRate >= 50 -> Color(0xFFD97706) to Color(0xFFFEF3C7)
        else -> Color(0xFFDC2626) to Color(0xFFFEF2F2)
    }

    Box(
        modifier = Modifier
            .background(bgColor, shape = RoundedCornerShape(8.dp))
            .border(1.dp, color.copy(alpha = 0.2f), shape = RoundedCornerShape(8.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = "$successRate% OK",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp
            ),
            color = color
        )
    }
}

/**
 * Global banner showing active device network proxy with a disconnect button.
 */
@Composable
fun ActiveDeviceProxyBanner(
    appliedProxy: Pair<com.example.data.model.ProxyEntity, String>?,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    appliedProxy?.let { (proxy, protocol) ->
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFFECFDF5)
            ),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.5f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(Color(0xFF10B981), shape = CircleShape)
                    )
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "ACTIVE NETWORK PROXY",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = Color(0xFF047857)
                                )
                            )
                            ProtocolBadge(protocol = protocol)
                        }
                        Text(
                            text = "${proxy.ip}:${proxy.port} (${proxy.country}) • Quality: ${proxy.qualityScore}/100",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = Color(0xFF065F46)
                            )
                        )
                    }
                }

                androidx.compose.material3.OutlinedButton(
                    onClick = onDisconnect,
                    shape = RoundedCornerShape(8.dp),
                    colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                        contentColor = Color(0xFFDC2626)
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFCA5A5)),
                    modifier = Modifier.height(32.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                ) {
                    Text(text = "Disconnect", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Status Indicator Card for showing metrics
 */
@Composable
fun StatCard(
    title: String,
    value: String,
    color: Color = MaterialTheme.colorScheme.onSurface,
    subValue: String? = null,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    fontSize = 10.sp
                ),
                color = Color(0xFF64748B) // Slate-500
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = color,
                    fontSize = 22.sp,
                    letterSpacing = (-0.5).sp
                )
            )
            if (subValue != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subValue,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = Color(0xFF10B981) // emerald-500
                )
            }
        }
    }
}

/**
 * Customizable Proxy Rotation Strategy Selector Component.
 * Supports Random, Sequential (Round-Robin), and Quality-Based selection.
 */
@Composable
fun RotationStrategySelector(
    selectedStrategy: RotationStrategy,
    onStrategySelected: (RotationStrategy) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ROTATION STRATEGY",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        fontSize = 10.sp
                    ),
                    color = Color(0xFF64748B)
                )
                Box(
                    modifier = Modifier
                        .background(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(6.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = selectedStrategy.shortName,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Strategy choice cards / segmented buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RotationStrategy.values().forEach { strategy ->
                    val isSelected = strategy == selectedStrategy
                    val (icon, tint) = when (strategy) {
                        RotationStrategy.RANDOM -> Icons.Default.Shuffle to Color(0xFF3B82F6) // blue
                        RotationStrategy.SEQUENTIAL -> Icons.Default.FormatListNumbered to Color(0xFF8B5CF6) // purple
                        RotationStrategy.QUALITY_BASED -> Icons.Default.Star to Color(0xFF10B981) // emerald
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            )
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onStrategySelected(strategy) }
                            .padding(vertical = 10.dp, horizontal = 6.dp)
                            .testTag("strategy_btn_${strategy.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = strategy.title,
                                tint = if (isSelected) MaterialTheme.colorScheme.primary else tint,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = strategy.shortName,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 11.sp
                                ),
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Strategy description snippet
            Text(
                text = selectedStrategy.description,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = Color(0xFF64748B)
            )
        }
    }
}

/**
 * Anonymity Breakdown Card with multi-segment visual progress indicator.
 */
@Composable
fun AnonymityBreakdownCard(
    eliteCount: Int,
    anonymousCount: Int,
    transparentCount: Int,
    modifier: Modifier = Modifier
) {
    val total = eliteCount + anonymousCount + transparentCount
    val elitePct = if (total > 0) (eliteCount.toFloat() / total * 100).toInt() else 0
    val anonPct = if (total > 0) (anonymousCount.toFloat() / total * 100).toInt() else 0
    val transPct = if (total > 0) (transparentCount.toFloat() / total * 100).toInt() else 0

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = "Anonymity Distribution",
                    tint = Color(0xFF7C3AED),
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Anonymity Level Distribution",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                )
            }

            // Segmented colored distribution bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xFFE2E8F0))
            ) {
                if (total > 0) {
                    if (eliteCount > 0) {
                        Box(
                            modifier = Modifier
                                .weight(eliteCount.toFloat())
                                .fillMaxSize()
                                .background(Color(0xFF7C3AED)) // Purple
                        )
                    }
                    if (anonymousCount > 0) {
                        Box(
                            modifier = Modifier
                                .weight(anonymousCount.toFloat())
                                .fillMaxSize()
                                .background(Color(0xFFD97706)) // Amber
                        )
                    }
                    if (transparentCount > 0) {
                        Box(
                            modifier = Modifier
                                .weight(transparentCount.toFloat())
                                .fillMaxSize()
                                .background(Color(0xFF64748B)) // Slate
                        )
                    }
                }
            }

            // Stat row chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Elite
                Column(horizontalAlignment = Alignment.Start) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(Color(0xFF7C3AED), RoundedCornerShape(4.dp))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Elite",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                    Text(
                        text = "$eliteCount ($elitePct%)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF7C3AED)
                    )
                }

                // Anonymous
                Column(horizontalAlignment = Alignment.Start) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(Color(0xFFD97706), RoundedCornerShape(4.dp))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Anonymous",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                    Text(
                        text = "$anonymousCount ($anonPct%)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFFD97706)
                    )
                }

                // Transparent
                Column(horizontalAlignment = Alignment.Start) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(Color(0xFF64748B), RoundedCornerShape(4.dp))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Transparent",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                    Text(
                        text = "$transparentCount ($transPct%)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF64748B)
                    )
                }
            }
        }
    }
}

/**
 * Whitelist Pinned Badge
 */
@Composable
fun WhitelistBadge(
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(Color(0xFFFEF3C7), shape = RoundedCornerShape(8.dp))
            .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.4f), shape = RoundedCornerShape(8.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.PushPin,
                contentDescription = "Pinned Whitelist",
                tint = Color(0xFFB45309),
                modifier = Modifier.size(10.dp)
            )
            Text(
                text = "WHITELIST",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.5.sp,
                    letterSpacing = 0.5.sp
                ),
                color = Color(0xFFB45309)
            )
        }
    }
}

/**
 * Interactive Whitelist Pin Toggle Button
 */
@Composable
fun WhitelistPinButton(
    isPinned: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(
                if (isPinned) Color(0xFFFEF3C7) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            )
            .border(
                1.dp,
                if (isPinned) Color(0xFFF59E0B) else Color.Transparent,
                CircleShape
            )
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
            contentDescription = if (isPinned) "Unpin from Whitelist" else "Pin to Whitelist",
            tint = if (isPinned) Color(0xFFD97706) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(18.dp)
        )
    }
}
