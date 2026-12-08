package com.example.pingo.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.pingo.domain.model.LatencyQuality
import com.example.pingo.domain.model.PacketStatus
import com.example.pingo.domain.model.PingPacketResult
import com.example.pingo.domain.model.PingStatistics
import com.example.pingo.util.PersianUtils
import com.example.ui.theme.LatencyFast
import com.example.ui.theme.LatencyMedium
import com.example.ui.theme.LatencySlow
import com.example.ui.theme.PingoCyanAccent
import com.example.ui.theme.PingoTealDark
import com.example.ui.theme.PingoTealPrimary

/**
 * دکمه بزرگ شروع/توقف پینگ با شیب رنگی مدرن و ارتفاع استاندارد دسترس‌پذیری
 */
@Composable
fun GradientPingActionButton(
    isRunning: Boolean,
    onStartClick: () -> Unit,
    onStopClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val brush = if (isRunning) {
        Brush.horizontalGradient(
            colors = listOf(Color(0xFFE53935), Color(0xFFFF7043))
        )
    } else {
        Brush.horizontalGradient(
            colors = listOf(PingoTealDark, PingoTealPrimary, PingoCyanAccent)
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(brush)
            .clickable(onClick = if (isRunning) onStopClick else onStartClick)
            .testTag(if (isRunning) "stop_ping_button" else "start_ping_button")
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (isRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                contentDescription = stringResource(
                    if (isRunning) R.string.ping_stop else R.string.ping_start
                ),
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(if (isRunning) R.string.ping_stop else R.string.ping_start),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
        }
    }
}

/**
 * افکت درخشش (Loading Shimmer) هنگام انتظار برای دریافت نخستین بسته پینگ
 */
@Composable
fun PingLoadingShimmer(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_offset"
    )

    val baseColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val highlightColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
    val shimmerBrush = Brush.linearGradient(
        colors = listOf(baseColor, highlightColor, baseColor),
        start = Offset(translateAnim - 300f, 0f),
        end = Offset(translateAnim, 160f)
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        repeat(3) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(shimmerBrush)
            )
        }
    }
}

/**
 * ردیف نمایش نتیجه هر بسته پینگ با انیمیشن ورود نرم و رنگ‌بندی کیفیت تأخیر
 */
@Composable
fun PacketResultRow(
    packet: PingPacketResult,
    modifier: Modifier = Modifier
) {
    var visible by remember(packet.sequenceNumber, packet.timestampMillis) { mutableStateOf(false) }
    LaunchedEffect(packet.sequenceNumber, packet.timestampMillis) {
        visible = true
    }

    val qualityColor = when (packet.quality) {
        LatencyQuality.FAST -> LatencyFast
        LatencyQuality.MEDIUM -> LatencyMedium
        LatencyQuality.SLOW -> LatencySlow
    }

    val statusText = when (packet.status) {
        PacketStatus.SUCCESS -> stringResource(R.string.ping_status_success)
        PacketStatus.TIMEOUT -> stringResource(R.string.ping_status_timeout)
        PacketStatus.FAILED -> stringResource(R.string.ping_status_failed)
    }

    val statusIcon = when (packet.status) {
        PacketStatus.SUCCESS -> Icons.Rounded.CheckCircle
        PacketStatus.TIMEOUT -> Icons.Rounded.HourglassEmpty
        PacketStatus.FAILED -> Icons.Rounded.ErrorOutline
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)) + slideInVertically(
            animationSpec = spring(dampingRatio = 0.8f, stiffness = 450f),
            initialOffsetY = { it / 3 }
        )
    ) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            shadowElevation = 1.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // شماره بسته
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(qualityColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = PersianUtils.formatInt(packet.sequenceNumber),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = qualityColor
                        )
                    }

                    Column {
                        Text(
                            text = if (packet.responseTimeMs != null) {
                                "${PersianUtils.formatDecimal(packet.responseTimeMs, 1)} میلی‌ثانیه"
                            } else {
                                "—"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "TTL: ${packet.ttl?.let { PersianUtils.formatInt(it) } ?: "—"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // نشان وضعیت
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = qualityColor.copy(alpha = 0.14f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = statusText,
                            tint = qualityColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = qualityColor
                        )
                    }
                }
            }
        }
    }
}

/**
 * کارت آمار خلاصه پینگ (میانگین، کمینه/بیشینه، ارسالی/دریافتی/ازدست‌رفته، اتلاف، جیتر و نمودار Sparkline)
 */
@Composable
fun SummaryStatisticsCard(
    statistics: PingStatistics,
    latencies: List<Double>,
    modifier: Modifier = Modifier
) {
    // انیمیشن نرم تغییر عدد میانگین زمان پاسخ
    val animatedAvg by animateFloatAsState(
        targetValue = (statistics.avgTimeMs ?: 0.0).toFloat(),
        animationSpec = tween(durationMillis = 280),
        label = "avg_ms_anim"
    )

    val lossColor = when {
        statistics.packetLossPercent == 0.0 -> LatencyFast
        statistics.packetLossPercent <= 30.0 -> LatencyMedium
        else -> LatencySlow
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.stats_summary_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = lossColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "${stringResource(R.string.stats_packet_loss)}: ${PersianUtils.formatDecimal(statistics.packetLossPercent, 0)}٪",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = lossColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // نمودار جرقه‌ای Sparkline
            PingSparklineChart(latencies = latencies)

            // ردیف اول متریک‌ها: میانگین، کمینه/بیشینه، جیتر
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatMetricTile(
                    label = stringResource(R.string.stats_average),
                    value = if (statistics.avgTimeMs != null) {
                        "${PersianUtils.formatDecimal(animatedAvg.toDouble(), 1)} ms"
                    } else {
                        "—"
                    },
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                StatMetricTile(
                    label = stringResource(R.string.stats_min_max),
                    value = if (statistics.minTimeMs != null && statistics.maxTimeMs != null) {
                        "${PersianUtils.formatDecimal(statistics.minTimeMs, 0)} / ${PersianUtils.formatDecimal(statistics.maxTimeMs, 0)}"
                    } else {
                        "—"
                    },
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
                StatMetricTile(
                    label = stringResource(R.string.stats_jitter),
                    value = if (statistics.jitterMs != null) {
                        "${PersianUtils.formatDecimal(statistics.jitterMs, 1)} ms"
                    } else {
                        "—"
                    },
                    accentColor = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
            }

            // ردیف دوم متریک‌ها: ارسالی / دریافتی / ازدست‌رفته
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatMetricTile(
                    label = stringResource(R.string.stats_sent),
                    value = PersianUtils.formatInt(statistics.sent),
                    accentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                StatMetricTile(
                    label = stringResource(R.string.stats_received),
                    value = PersianUtils.formatInt(statistics.received),
                    accentColor = LatencyFast,
                    modifier = Modifier.weight(1f)
                )
                StatMetricTile(
                    label = stringResource(R.string.stats_lost),
                    value = PersianUtils.formatInt(statistics.lost),
                    accentColor = if (statistics.lost > 0) LatencySlow else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun StatMetricTile(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = accentColor,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}
