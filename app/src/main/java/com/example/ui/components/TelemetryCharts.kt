package com.example.ui.components

import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.MonoMetricLarge
import com.example.ui.theme.MonoMetricSmall
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun isReducedMotionEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
}

/**
 * Precision 240-degree hardware arc gauge with tick graduations and smooth spring animation.
 */
@Composable
fun CircularArcGauge(
    percent: Float,
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 116.dp,
    subLabel: String? = null,
) {
    val clamped = percent.coerceIn(0f, 100f)
    val reducedMotion = isReducedMotionEnabled()
    val animatedPercent by animateFloatAsState(
        targetValue = clamped,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.78f, stiffness = 260f),
        label = "gauge_sweep",
    )
    val trackColor = LocalTelemetryColors.current.gaugeTrack
    val subtleTick = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)

    Box(
        modifier = modifier
            .size(size)
            .semantics {
                contentDescription = "$label ${clamped.roundToInt()} percent"
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = this.size.minDimension * 0.095f
            val inset = strokeWidth * 0.9f
            val arcSize = Size(this.size.width - inset * 2f, this.size.height - inset * 2f)
            val topLeft = Offset(inset, inset)
            val startAngle = 150f
            val totalSweep = 240f

            // Subtle graduation ticks around inner rim
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val tickOuter = (arcSize.minDimension / 2f) - strokeWidth * 0.75f
            val tickInner = tickOuter - 4.dp.toPx()
            for (i in 0..12) {
                val angleDeg = startAngle + (totalSweep / 12f) * i
                val rad = angleDeg * (PI / 180.0)
                val p1 = Offset(
                    x = center.x + (tickInner * cos(rad)).toFloat(),
                    y = center.y + (tickInner * sin(rad)).toFloat(),
                )
                val p2 = Offset(
                    x = center.x + (tickOuter * cos(rad)).toFloat(),
                    y = center.y + (tickOuter * sin(rad)).toFloat(),
                )
                drawLine(
                    color = subtleTick,
                    start = p1,
                    end = p2,
                    strokeWidth = 1.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Background arc track
            drawArc(
                color = trackColor,
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )

            // Active sweep arc with glow underlay
            val activeSweep = (animatedPercent / 100f) * totalSweep
            if (activeSweep > 0.5f) {
                drawArc(
                    color = accentColor.copy(alpha = 0.22f),
                    startAngle = startAngle,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth * 1.65f, cap = StrokeCap.Round),
                )
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to accentColor.copy(alpha = 0.75f),
                        0.5f to accentColor,
                        1.0f to accentColor,
                        center = center,
                    ),
                    startAngle = startAngle,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "${animatedPercent.roundToInt()}%",
                style = MonoMetricLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!subLabel.isNullOrBlank()) {
                Text(
                    text = subLabel,
                    style = MonoMetricSmall,
                    color = accentColor,
                )
            }
        }
    }
}

/**
 * Live scrolling telemetry sparkline with gradient fill and reference gridlines.
 */
@Composable
fun LiveSparklineChart(
    values: List<Float>,
    lineColor: Color,
    modifier: Modifier = Modifier,
    maxValue: Float = 100f,
    secondaryValues: List<Float>? = null,
    secondaryColor: Color = lineColor.copy(alpha = 0.6f),
    chartDescription: String = "Live telemetry history chart",
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = chartDescription },
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Reference horizontal grid lines (25%, 50%, 75%)
        listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
            val y = h * frac
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.dp.toPx(),
            )
        }

        val resolvedMax = maxValue.coerceAtLeast(1f)

        fun drawSeries(series: List<Float>, color: Color, fillArea: Boolean) {
            if (series.size < 2) return
            val stepX = w / (series.size - 1).coerceAtLeast(1)
            val linePath = Path()
            val areaPath = Path()

            series.forEachIndexed { idx, rawVal ->
                val clamped = rawVal.coerceIn(0f, resolvedMax)
                val x = idx * stepX
                val y = h - (clamped / resolvedMax) * (h - 6.dp.toPx()) - 3.dp.toPx()
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    areaPath.moveTo(x, h)
                    areaPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    areaPath.lineTo(x, y)
                }
            }

            if (fillArea) {
                areaPath.lineTo(w, h)
                areaPath.close()
                drawPath(
                    path = areaPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(color.copy(alpha = 0.28f), color.copy(alpha = 0.0f)),
                        startY = 0f,
                        endY = h,
                    ),
                )
            }

            drawPath(
                path = linePath,
                color = color,
                style = Stroke(
                    width = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )

            // Live terminal dot
            val lastVal = series.last().coerceIn(0f, resolvedMax)
            val lastY = h - (lastVal / resolvedMax) * (h - 6.dp.toPx()) - 3.dp.toPx()
            drawCircle(
                color = color.copy(alpha = 0.35f),
                radius = 5.5.dp.toPx(),
                center = Offset(w - 2.dp.toPx(), lastY),
            )
            drawCircle(
                color = color,
                radius = 2.8.dp.toPx(),
                center = Offset(w - 2.dp.toPx(), lastY),
            )
        }

        if (!secondaryValues.isNullOrEmpty()) {
            drawSeries(secondaryValues, secondaryColor, fillArea = false)
        }
        drawSeries(values, lineColor, fillArea = true)
    }
}

/**
 * Precision segmented horizontal utilization bar.
 */
@Composable
fun SegmentedTelemetryBar(
    percent: Float,
    accentColor: Color,
    modifier: Modifier = Modifier,
    segments: Int = 20,
    barHeight: Dp = 8.dp,
) {
    val clamped = percent.coerceIn(0f, 100f)
    val reducedMotion = isReducedMotionEnabled()
    val animatedPct by animateFloatAsState(
        targetValue = clamped,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.85f, stiffness = 300f),
        label = "seg_bar",
    )
    val trackColor = LocalTelemetryColors.current.gaugeTrack

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight),
    ) {
        val gap = 3.dp.toPx()
        val totalGaps = gap * (segments - 1)
        val segWidth = ((size.width - totalGaps) / segments).coerceAtLeast(2f)
        val filledCount = ((animatedPct / 100f) * segments).roundToInt().coerceIn(0, segments)
        val radius = CornerRadius(2.dp.toPx(), 2.dp.toPx())

        for (i in 0 until segments) {
            val left = i * (segWidth + gap)
            drawRoundRect(
                color = if (i < filledCount) accentColor else trackColor,
                topLeft = Offset(left, 0f),
                size = Size(segWidth, size.height),
                cornerRadius = radius,
            )
        }
    }
}

/**
 * Animated LED status badge (LIVE, PAUSED, OFFLINE, CONNECTING).
 */
@Composable
fun StatusLedBadge(
    label: String,
    color: Color,
    pulsing: Boolean,
    modifier: Modifier = Modifier,
) {
    val shouldPulse = pulsing && !isReducedMotionEnabled()
    val infinite = rememberInfiniteTransition(label = "led_pulse")
    val pulseAlpha by infinite.animateFloat(
        initialValue = if (shouldPulse) 0.35f else 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "led_alpha",
    )

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .alpha(if (shouldPulse) pulseAlpha else 1f)
                    .background(color, CircleShape),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color,
            )
        }
    }
}

/**
 * Reusable precision telemetry container card with hairline border.
 */
@Composable
fun TelemetryCard(
    modifier: Modifier = Modifier,
    borderColor: Color = LocalTelemetryColors.current.cardBorder,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Box(modifier = Modifier.padding(16.dp)) {
            content()
        }
    }
}

@Composable
fun MetricPill(
    label: String,
    value: String,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, LocalTelemetryColors.current.cardBorder.copy(alpha = 0.65f)),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MonoMetricSmall,
                color = accentColor,
            )
        }
    }
}
