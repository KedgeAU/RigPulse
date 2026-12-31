package com.example.wear.ui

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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material.CircularProgressIndicator
import androidx.wear.compose.material.HorizontalPageIndicator
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.PageIndicatorState
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import com.example.wear.R
import com.example.wear.model.WearDeviceSummary
import com.example.wear.model.WearFleetContract
import com.example.wear.model.WearFleetSnapshot
import com.example.wear.model.WearTempSeverity

@Composable
fun WearRigPulseApp(
    snapshot: WearFleetSnapshot,
    isRefreshing: Boolean,
    onRequestRefresh: () -> Unit,
) {
    val devices = snapshot.devices

    WearRigPulseTheme(isBasalt = snapshot.isBasalt) {
        val palette = LocalWearPalette.current
        if (devices.isEmpty()) {
            WearEmptyCircularScreen(
                isRefreshing = isRefreshing,
                onRequestRefresh = onRequestRefresh,
            )
            return@WearRigPulseTheme
        }

        val initialPage = remember(devices.size) {
            WearFleetContract.defaultTileDeviceIndex(devices).coerceIn(0, (devices.size - 1).coerceAtLeast(0))
        }
        val pagerState = rememberPagerState(
            initialPage = initialPage,
            pageCount = { devices.size },
        )
        val pageIndicatorState = remember(pagerState, devices.size) {
            object : PageIndicatorState {
                override val pageOffset: Float
                    get() = pagerState.currentPageOffsetFraction
                override val selectedPage: Int
                    get() = pagerState.currentPage
                override val pageCount: Int
                    get() = devices.size
            }
        }

        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.bgDeep),
            pageIndicator = {
                if (devices.size > 1) {
                    HorizontalPageIndicator(
                        pageIndicatorState = pageIndicatorState,
                        selectedColor = palette.accent,
                        unselectedColor = palette.border,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
            },
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.bgDeep),
            ) { pageIndex ->
                WearCircularDevicePage(
                    device = devices[pageIndex],
                    isRefreshing = isRefreshing,
                    onRequestRefresh = onRequestRefresh,
                )
            }
        }
    }
}

@Composable
private fun WearCircularDevicePage(
    device: WearDeviceSummary,
    isRefreshing: Boolean,
    onRequestRefresh: () -> Unit,
) {
    val palette = LocalWearPalette.current
    val dotColor = if (device.online) palette.ok else palette.error
    val osColor = when {
        device.osLabel.equals("macOS", ignoreCase = true) -> palette.macAccent
        device.osLabel.equals("Android", ignoreCase = true) -> palette.ok
        device.osLabel.equals("Windows", ignoreCase = true) -> palette.textBody
        else -> palette.info
    }
    val severity = WearFleetContract.classifyTempSeverity(device.tempC, device.tempLabel)
    val tempColor = when (severity) {
        WearTempSeverity.COOL -> palette.ok
        WearTempSeverity.WARM -> palette.warn
        WearTempSeverity.HOT -> palette.error
        WearTempSeverity.NONE -> palette.textMuted
    }
    val ringColor = when (severity) {
        WearTempSeverity.COOL -> palette.ok
        WearTempSeverity.WARM -> palette.warn
        WearTempSeverity.HOT -> palette.error
        WearTempSeverity.NONE -> palette.border
    }

    val shortName = WearFleetContract.shortTileDeviceName(device.name, device.osLabel)
    val tempValue = WearFleetContract.formatTemp(device.tempC)
    val tempLabel = WearFleetContract.formatTempCaption(device.tempLabel)
    val freeRam = WearFleetContract.formatFreeRam(device.freeRamGb)
    val freeCpu = WearFleetContract.formatFreeCpu(device.freeCpuPct)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bgDeep)
            .semantics {
                val stateLabel = if (device.online) "Online" else "Offline"
                contentDescription = "$shortName, ${device.osLabel}, $stateLabel, $tempLabel $tempValue, Free RAM $freeRam, Free CPU $freeCpu"
            },
        contentAlignment = Alignment.Center,
    ) {
        // 2dp outer thermal bezel ring
        ThermalBezelRing(color = ringColor)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // Top: online dot + short name + platform-colored OS pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(dotColor, CircleShape),
                )
                Text(
                    text = shortName,
                    color = palette.textPrimary,
                    fontFamily = palette.bodyFont,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.surface)
                        .border(1.dp, palette.border, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = device.osLabel,
                        color = osColor,
                        style = palette.monoLabel,
                        maxLines = 1,
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Center: huge tabular mono temp + CPU TEMP / BATT TEMP
            Text(
                text = tempValue,
                style = palette.monoMetric.copy(
                    fontSize = 32.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = tempColor,
                maxLines = 1,
            )
            Text(
                text = tempLabel,
                style = palette.monoLabel.copy(fontSize = 9.5.sp),
                color = palette.textBody,
                maxLines = 1,
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Below: two balanced mini-stat pills (FREE RAM & FREE CPU)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WearMiniStatPill(
                    value = freeRam,
                    label = "FREE RAM",
                    modifier = Modifier.weight(1f),
                )
                WearMiniStatPill(
                    value = freeCpu,
                    label = "FREE CPU",
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Compact refresh pill above curved HorizontalPageIndicator
            CompactRefreshButton(
                isRefreshing = isRefreshing,
                onClick = onRequestRefresh,
            )
        }
    }
}

@Composable
private fun WearMiniStatPill(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalWearPalette.current
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.border, shape)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value,
            style = palette.monoMetric.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            style = palette.monoLabel.copy(fontSize = 8.sp),
            color = palette.textBody,
            maxLines = 1,
        )
    }
}

@Composable
private fun CompactRefreshButton(
    isRefreshing: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalWearPalette.current
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.border, shape)
            .clickable(enabled = !isRefreshing, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (isRefreshing) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 2.dp,
                indicatorColor = palette.accent,
                trackColor = palette.border,
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.wear_action_refresh),
                    tint = palette.accent,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = stringResource(R.string.wear_action_refresh),
                    color = palette.textBody,
                    style = palette.monoLabel.copy(fontSize = 9.5.sp),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun WearEmptyCircularScreen(
    isRefreshing: Boolean,
    onRequestRefresh: () -> Unit,
) {
    val palette = LocalWearPalette.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bgDeep),
        contentAlignment = Alignment.Center,
    ) {
        ThermalBezelRing(color = palette.border)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.app_name),
                color = palette.accent,
                fontFamily = palette.bodyFont,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.wear_waiting_body),
                color = palette.textBody,
                fontFamily = palette.bodyFont,
                fontSize = 11.5.sp,
                textAlign = TextAlign.Center,
            )
            CompactRefreshButton(
                isRefreshing = isRefreshing,
                onClick = onRequestRefresh,
            )
        }
    }
}

@Composable
private fun ThermalBezelRing(color: Color) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val strokePx = 2.dp.toPx()
        val insetPx = 3.dp.toPx()
        val radius = (size.minDimension / 2f) - insetPx - (strokePx / 2f)
        if (radius > 0f) {
            drawCircle(
                color = color,
                radius = radius,
                style = Stroke(width = strokePx),
            )
        }
    }
}
