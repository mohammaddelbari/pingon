package com.example.pingo.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.pingo.domain.model.HostTrendPoint
import com.example.pingo.util.PersianUtils
import com.example.ui.theme.CompareSecondaryColor
import com.example.ui.theme.PingoTealPrimary

/**
 * نمودار جرقه‌ای (Sparkline) زنده برای نمایش نوسان زمان پاسخ بسته‌های پینگ
 * با شیب رنگی نرم و نقاط شاخص کمینه و بیشینه
 */
@Composable
fun PingSparklineChart(
    latencies: List<Double>,
    modifier: Modifier = Modifier,
    lineColor: Color = PingoTealPrimary
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)

    if (latencies.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(72.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "داده‌ای برای رسم نمودار موجود نیست",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(76.dp)
    ) {
        val w = size.width
        val h = size.height
        val padH = 12f
        val padV = 10f
        val usableW = (w - padH * 2).coerceAtLeast(1f)
        val usableH = (h - padV * 2).coerceAtLeast(1f)

        // خطوط راهنمای افقی ملایم
        val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
        for (i in 0..2) {
            val y = padV + usableH * (i / 2f)
            drawLine(
                color = gridColor,
                start = Offset(padH, y),
                end = Offset(w - padH, y),
                strokeWidth = 1.5f,
                pathEffect = dash
            )
        }

        val minVal = latencies.minOrNull() ?: 0.0
        val maxVal = latencies.maxOrNull() ?: 1.0
        val range = (maxVal - minVal).takeIf { it > 0.5 } ?: (maxVal.coerceAtLeast(10.0) * 0.4)
        val baselineMin = (minVal - range * 0.15).coerceAtLeast(0.0)
        val baselineRange = ((maxVal + range * 0.15) - baselineMin).coerceAtLeast(1.0)

        val points = latencies.mapIndexed { index, value ->
            val x = if (latencies.size == 1) {
                w / 2f
            } else {
                padH + usableW * (index.toFloat() / (latencies.size - 1).toFloat())
            }
            val normalized = ((value - baselineMin) / baselineRange).toFloat().coerceIn(0f, 1f)
            val y = padV + usableH * (1f - normalized)
            Offset(x, y)
        }

        if (points.size >= 2) {
            val strokePath = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (i in 1 until points.size) {
                    val prev = points[i - 1]
                    val curr = points[i]
                    val midX = (prev.x + curr.x) / 2f
                    cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                }
            }

            val fillPath = Path().apply {
                addPath(strokePath)
                lineTo(points.last().x, h - padV)
                lineTo(points.first().x, h - padV)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        lineColor.copy(alpha = 0.34f),
                        lineColor.copy(alpha = 0.02f)
                    ),
                    startY = padV,
                    endY = h - padV
                )
            )

            drawPath(
                path = strokePath,
                color = lineColor,
                style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        points.forEachIndexed { idx, pt ->
            val isLast = idx == points.lastIndex
            drawCircle(
                color = if (isLast) lineColor else lineColor.copy(alpha = 0.85f),
                radius = if (isLast) 7f else 4.5f,
                center = pt
            )
            if (isLast) {
                drawCircle(
                    color = lineColor.copy(alpha = 0.25f),
                    radius = 14f,
                    center = pt
                )
            }
        }
    }
}

/**
 * نمودار خطی روند میانگین زمان پاسخ یک میزبان در طول زمان
 */
@Composable
fun HostTrendChart(
    points: List<HostTrendPoint>,
    modifier: Modifier = Modifier,
    lineColor: Color = PingoTealPrimary
) {
    if (points.isEmpty()) return

    val values = points.map { it.avgTimeMs }
    val minVal = values.minOrNull() ?: 0.0
    val maxVal = values.maxOrNull() ?: 1.0
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "بیشینه: ${PersianUtils.formatMsShort(maxVal)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "کمینه: ${PersianUtils.formatMsShort(minVal)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(6.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            val w = size.width
            val h = size.height
            val padH = 16f
            val padV = 14f
            val usableW = (w - padH * 2).coerceAtLeast(1f)
            val usableH = (h - padV * 2).coerceAtLeast(1f)

            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            for (i in 0..3) {
                val y = padV + usableH * (i / 3f)
                drawLine(
                    color = gridColor,
                    start = Offset(padH, y),
                    end = Offset(w - padH, y),
                    strokeWidth = 1.5f,
                    pathEffect = dash
                )
            }

            val range = (maxVal - minVal).takeIf { it > 1.0 } ?: (maxVal.coerceAtLeast(10.0) * 0.4)
            val baseMin = (minVal - range * 0.1).coerceAtLeast(0.0)
            val baseRange = ((maxVal + range * 0.1) - baseMin).coerceAtLeast(1.0)

            val coords = values.mapIndexed { idx, v ->
                val x = if (values.size == 1) {
                    w / 2f
                } else {
                    padH + usableW * (idx.toFloat() / (values.size - 1).toFloat())
                }
                val norm = ((v - baseMin) / baseRange).toFloat().coerceIn(0f, 1f)
                Offset(x, padV + usableH * (1f - norm))
            }

            if (coords.size >= 2) {
                val path = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 1 until coords.size) {
                        lineTo(coords[i].x, coords[i].y)
                    }
                }
                val fill = Path().apply {
                    addPath(path)
                    lineTo(coords.last().x, h - padV)
                    lineTo(coords.first().x, h - padV)
                    close()
                }
                drawPath(
                    path = fill,
                    brush = Brush.verticalGradient(
                        colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent),
                        startY = padV,
                        endY = h - padV
                    )
                )
                drawPath(
                    path = path,
                    color = lineColor,
                    style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            coords.forEach { pt ->
                drawCircle(color = lineColor, radius = 6f, center = pt)
            }
        }

        if (points.size >= 2) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = PersianUtils.formatJalaliShortDate(points.first().timestampMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = PersianUtils.formatJalaliShortDate(points.last().timestampMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * نمودار مقایسه دو میزبان به صورت هم‌زمان بر روی یک مقیاس مشترک
 */
@Composable
fun HostComparisonChart(
    hostAName: String,
    hostAPoints: List<Double>,
    hostBName: String,
    hostBPoints: List<Double>,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val allValues = hostAPoints + hostBPoints
    if (allValues.isEmpty()) return

    val minVal = (allValues.minOrNull() ?: 0.0) * 0.9
    val maxVal = (allValues.maxOrNull() ?: 10.0) * 1.1
    val range = (maxVal - minVal).coerceAtLeast(1.0)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChartLegendItem(label = hostAName, color = PingoTealPrimary)
            ChartLegendItem(label = hostBName, color = CompareSecondaryColor)
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            val w = size.width
            val h = size.height
            val padH = 14f
            val padV = 14f
            val usableW = (w - padH * 2).coerceAtLeast(1f)
            val usableH = (h - padV * 2).coerceAtLeast(1f)

            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            for (i in 0..3) {
                val y = padV + usableH * (i / 3f)
                drawLine(
                    color = gridColor,
                    start = Offset(padH, y),
                    end = Offset(w - padH, y),
                    strokeWidth = 1.5f,
                    pathEffect = dash
                )
            }

            fun drawSeries(values: List<Double>, color: Color) {
                if (values.isEmpty()) return
                val pts = values.mapIndexed { idx, v ->
                    val x = if (values.size == 1) {
                        w / 2f
                    } else {
                        padH + usableW * (idx.toFloat() / (values.size - 1).toFloat())
                    }
                    val norm = ((v - minVal) / range).toFloat().coerceIn(0f, 1f)
                    Offset(x, padV + usableH * (1f - norm))
                }
                if (pts.size >= 2) {
                    val path = Path().apply {
                        moveTo(pts.first().x, pts.first().y)
                        for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                    }
                    drawPath(
                        path = path,
                        color = color,
                        style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                pts.forEach { drawCircle(color = color, radius = 6f, center = it) }
            }

            drawSeries(hostAPoints, PingoTealPrimary)
            drawSeries(hostBPoints, CompareSecondaryColor)
        }
    }
}

@Composable
private fun ChartLegendItem(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
