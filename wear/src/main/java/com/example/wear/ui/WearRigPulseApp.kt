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

    WearRigPulseTheme {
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
                .background(WearStormDeep),
            pageIndicator = {
                if (devices.size > 1) {
                    HorizontalPageIndicator(
                        pageIndicatorState = pageIndicatorState,
                        selectedColor = WearStormAccent,
                        unselectedColor = WearStormBorder,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
            },
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .background(WearStormDeep),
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
    val dotColor = if (device.online) WearStormGreen else WearStormCoral
    val osColor = when {
        device.osLabel.equals("macOS", ignoreCase = true) -> WearStormPurpleMac
        device.osLabel.equals("Android", ignoreCase = true) -> WearStormGreen
        device.osLabel.equals("Windows", ignoreCase = true) -> WearStormTextBody
        else -> WearStormCyan
    }
    val severity = WearFleetContract.classifyTempSeverity(device.tempC, device.tempLabel)
    val tempColor = when (severity) {
        WearTempSeverity.COOL -> WearStormGreen
        WearTempSeverity.WARM -> WearStormAmber
        WearTempSeverity.HOT -> WearStormCoral
        WearTempSeverity.NONE -> WearStormTextMuted
    }
    val ringColor = when (severity) {
        WearTempSeverity.COOL -> WearStormGreen
        WearTempSeverity.WARM -> WearStormAmber
        WearTempSeverity.HOT -> WearStormCoral
        WearTempSeverity.NONE -> WearStormBorder
    }

    val shortName = WearFleetContract.shortTileDeviceName(device.name, device.osLabel)
    val tempValue = WearFleetContract.formatTemp(device.tempC)
    val tempLabel = WearFleetContract.formatTempCaption(device.tempLabel)
    val freeRam = WearFleetContract.formatFreeRam(device.freeRamGb)
    val freeCpu = WearFleetContract.formatFreeCpu(device.freeCpuPct)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WearStormDeep)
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
                    color = WearStormTextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(WearStormSurface)
                        .border(1.dp, WearStormBorder, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = device.osLabel,
                        color = osColor,
                        style = WearMonoLabel,
                        maxLines = 1,
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Center: huge tabular JetBrains Mono temp + CPU TEMP / BATT TEMP
            Text(
                text = tempValue,
                fontFamily = WearJetBrainsMono,
                fontWeight = FontWeight.Bold,
                fontSize = 32.sp,
                lineHeight = 36.sp,
                style = WearMonoMetric.copy(
                    fontSize = 32.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = tempColor,
                maxLines = 1,
            )
            Text(
                text = tempLabel,
                style = WearMonoLabel.copy(fontSize = 9.5.sp),
                color = WearStormTextBody,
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
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(WearStormSurface)
            .border(1.dp, WearStormBorder, shape)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value,
            style = WearMonoMetric.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
            color = WearStormTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            style = WearMonoLabel.copy(fontSize = 8.sp),
            color = WearStormTextBody,
            maxLines = 1,
        )
    }
}

@Composable
private fun CompactRefreshButton(
    isRefreshing: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(WearStormSurface)
            .border(1.dp, WearStormBorder, shape)
            .clickable(enabled = !isRefreshing, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (isRefreshing) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 2.dp,
                indicatorColor = WearStormAccent,
                trackColor = WearStormBorder,
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.wear_action_refresh),
                    tint = WearStormAccent,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = stringResource(R.string.wear_action_refresh),
                    color = WearStormTextBody,
                    style = WearMonoLabel.copy(fontSize = 9.5.sp),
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
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WearStormDeep),
        contentAlignment = Alignment.Center,
    ) {
        ThermalBezelRing(color = WearStormBorder)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.app_name),
                color = WearStormAccent,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.wear_waiting_body),
                color = WearStormTextBody,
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
