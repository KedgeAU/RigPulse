package com.example.wear.tile

import androidx.concurrent.futures.CallbackToFutureAdapter
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DimensionBuilders.degrees
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.DimensionBuilders.sp
import androidx.wear.protolayout.DimensionBuilders.weight
import androidx.wear.protolayout.DimensionBuilders.wrap
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.StateBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.example.wear.WearMainActivity
import com.example.wear.data.WearFleetStore
import com.example.wear.model.WearDeviceSummary
import com.example.wear.model.WearFleetContract
import com.example.wear.model.WearTempSeverity
import com.google.common.util.concurrent.ListenableFuture

/**
 * Full-screen circular Wear OS Tile where the entire round OLED watch face is the card,
 * framed by a 2dp 360° temperature-status bezel ring (Arc/ArcLine), with a centered
 * hero readout, FREE RAM / FREE CPU pills, and ‹ · dots · › device switcher.
 */
class RigPulseTileService : TileService() {

    private var useBasalt: Boolean = false

    private val colorBgDeep: Int get() = if (useBasalt) 0xFF000000.toInt() else 0xFF1A1B26.toInt()
    private val colorSurface: Int get() = if (useBasalt) 0xFF171E27.toInt() else 0xFF292E42.toInt()
    private val colorBorder: Int get() = if (useBasalt) 0xFF2D3745.toInt() else 0xFF414868.toInt()
    private val colorTextPrimary: Int get() = if (useBasalt) 0xFFE6ECF2.toInt() else 0xFFC0CAF5.toInt()
    private val colorTextBody: Int get() = if (useBasalt) 0xFFA7B4C4.toInt() else 0xFFA9B1D6.toInt()
    private val colorMuted: Int get() = if (useBasalt) 0xFF788699.toInt() else 0xFF565F89.toInt()
    private val colorAccent: Int get() = if (useBasalt) 0xFFB0936A.toInt() else 0xFF7AA2F7.toInt()
    private val colorCyan: Int get() = if (useBasalt) 0xFF6EA0BC.toInt() else 0xFF7DCFFF.toInt()
    private val colorPurpleMac: Int get() = if (useBasalt) 0xFFB0936A.toInt() else 0xFFBB9AF7.toInt()
    private val colorGreen: Int get() = if (useBasalt) 0xFF6D9C7E.toInt() else 0xFF9ECE6A.toInt()
    private val colorAmber: Int get() = if (useBasalt) 0xFFC2955B.toInt() else 0xFFFF9E64.toInt()
    private val colorCoral: Int get() = if (useBasalt) 0xFFBE6B6B.toInt() else 0xFFF7768E.toInt()

    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> =
        CallbackToFutureAdapter.getFuture { completer ->
            val snapshot = WearFleetStore.load(applicationContext)
            useBasalt = snapshot.isBasalt
            val devices = snapshot.devices

            val selectedIndex = resolveSelectedIndex(
                devices = devices,
                lastClickableId = requestParams.currentState.lastClickableId,
            )

            val rootElement = buildTileLayout(
                devices = devices,
                selectedIndex = selectedIndex,
            )

            val timeline = TimelineBuilders.Timeline.Builder()
                .addTimelineEntry(
                    TimelineBuilders.TimelineEntry.Builder()
                        .setLayout(
                            LayoutElementBuilders.Layout.Builder()
                                .setRoot(rootElement)
                                .build(),
                        )
                        .build(),
                )
                .build()

            val tile = TileBuilders.Tile.Builder()
                .setResourcesVersion(RESOURCES_VERSION)
                .setFreshnessIntervalMillis(60_000L)
                .setTileTimeline(timeline)
                .build()

            completer.set(tile)
            "rigpulse_tile_request"
        }

    override fun onTileResourcesRequest(
        requestParams: RequestBuilders.ResourcesRequest,
    ): ListenableFuture<ResourceBuilders.Resources> =
        CallbackToFutureAdapter.getFuture { completer ->
            val resources = ResourceBuilders.Resources.Builder()
                .setVersion(RESOURCES_VERSION)
                .build()
            completer.set(resources)
            "rigpulse_tile_resources"
        }

    private fun resolveSelectedIndex(
        devices: List<WearDeviceSummary>,
        lastClickableId: String,
    ): Int {
        if (devices.isEmpty()) return 0

        val savedId = WearFleetStore.loadSelectedTileDeviceId(applicationContext)
        val baseIndex = savedId?.let { id -> devices.indexOfFirst { it.id == id } }
            ?.takeIf { it >= 0 }
            ?: WearFleetContract.defaultTileDeviceIndex(devices)

        val nextIndex = when (lastClickableId) {
            CLICK_PREV_DEVICE -> (baseIndex - 1 + devices.size) % devices.size
            CLICK_NEXT_DEVICE -> (baseIndex + 1) % devices.size
            else -> baseIndex
        }

        WearFleetStore.saveSelectedTileDeviceId(applicationContext, devices[nextIndex].id)
        return nextIndex
    }

    private fun resolveTempRingColor(device: WearDeviceSummary?): Int {
        if (device == null) return colorBorder
        return when (WearFleetContract.classifyTempSeverity(device.tempC, device.tempLabel)) {
            WearTempSeverity.COOL -> colorGreen
            WearTempSeverity.WARM -> colorAmber
            WearTempSeverity.HOT -> colorCoral
            WearTempSeverity.NONE -> colorBorder
        }
    }

    private fun buildTileLayout(
        devices: List<WearDeviceSummary>,
        selectedIndex: Int,
    ): LayoutElementBuilders.LayoutElement {
        val openAppAction = ActionBuilders.LaunchAction.Builder()
            .setAndroidActivity(
                ActionBuilders.AndroidActivity.Builder()
                    .setPackageName(packageName)
                    .setClassName(WearMainActivity::class.java.name)
                    .build(),
            )
            .build()

        val activeDevice = devices.getOrNull(selectedIndex.coerceIn(0, (devices.size - 1).coerceAtLeast(0)))
        val ringColor = resolveTempRingColor(activeDevice)

        // Subtle 2dp 360° circular bezel ring tinted to the active device's temperature status
        val bezelRing = LayoutElementBuilders.Arc.Builder()
            .setAnchorAngle(degrees(0f))
            .setAnchorType(LayoutElementBuilders.ARC_ANCHOR_START)
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setPadding(
                        ModifiersBuilders.Padding.Builder()
                            .setAll(dp(3f))
                            .build(),
                    )
                    .build(),
            )
            .addContent(
                LayoutElementBuilders.ArcLine.Builder()
                    .setLength(degrees(360f))
                    .setThickness(dp(2f))
                    .setColor(argb(ringColor))
                    .build(),
            )
            .build()

        val safeContentColumn = LayoutElementBuilders.Column.Builder()
            .setWidth(expand())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)

        if (activeDevice == null) {
            safeContentColumn.addContent(buildEmptyContent(openAppAction))
        } else {
            safeContentColumn.addContent(buildCircularHeroContent(activeDevice, openAppAction))

            if (devices.size > 1) {
                safeContentColumn.addContent(
                    LayoutElementBuilders.Spacer.Builder().setHeight(dp(10f)).build(),
                )
                safeContentColumn.addContent(
                    buildBottomSwitcher(
                        count = devices.size,
                        selectedIndex = selectedIndex,
                    ),
                )
            }
        }

        val paddedContent = LayoutElementBuilders.Box.Builder()
            .setWidth(expand())
            .setHeight(expand())
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setPadding(
                        ModifiersBuilders.Padding.Builder()
                            .setStart(dp(22f))
                            .setEnd(dp(22f))
                            .setTop(dp(20f))
                            .setBottom(dp(16f))
                            .build(),
                    )
                    .build(),
            )
            .addContent(safeContentColumn.build())
            .build()

        // Edge-to-edge circular OLED canvas with bezel ring + centered safe-area content
        return LayoutElementBuilders.Box.Builder()
            .setWidth(expand())
            .setHeight(expand())
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setBackground(
                        ModifiersBuilders.Background.Builder()
                            .setColor(argb(colorBgDeep))
                            .build(),
                    )
                    .build(),
            )
            .addContent(bezelRing)
            .addContent(paddedContent)
            .build()
    }

    private fun buildCircularHeroContent(
        device: WearDeviceSummary,
        openAppAction: ActionBuilders.LaunchAction,
    ): LayoutElementBuilders.LayoutElement {
        val dotColor = if (device.online) colorGreen else colorCoral
        val osColor = when {
            device.osLabel.equals("macOS", ignoreCase = true) -> colorPurpleMac
            device.osLabel.equals("Android", ignoreCase = true) -> colorGreen
            device.osLabel.equals("Windows", ignoreCase = true) -> colorTextBody
            else -> colorCyan
        }
        val tempColor = when (WearFleetContract.classifyTempSeverity(device.tempC, device.tempLabel)) {
            WearTempSeverity.COOL -> colorGreen
            WearTempSeverity.WARM -> colorAmber
            WearTempSeverity.HOT -> colorCoral
            WearTempSeverity.NONE -> colorMuted
        }

        val shortName = WearFleetContract.shortTileDeviceName(device.name, device.osLabel)
        val tempValue = WearFleetContract.formatTemp(device.tempC)
        val tempLabel = WearFleetContract.formatTempCaption(device.tempLabel)
        val freeRam = WearFleetContract.formatFreeRam(device.freeRamGb)
        val freeCpu = WearFleetContract.formatFreeCpu(device.freeCpuPct)

        // Top: ● Mac Mini + compact OS pill
        val headerRow = LayoutElementBuilders.Row.Builder()
            .setWidth(wrap())
            .setHeight(wrap())
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .addContent(
                LayoutElementBuilders.Box.Builder()
                    .setWidth(dp(7f))
                    .setHeight(dp(7f))
                    .setModifiers(
                        ModifiersBuilders.Modifiers.Builder()
                            .setBackground(
                                ModifiersBuilders.Background.Builder()
                                    .setColor(argb(dotColor))
                                    .setCorner(
                                        ModifiersBuilders.Corner.Builder()
                                            .setRadius(dp(4f))
                                            .build(),
                                    )
                                    .build(),
                            )
                            .build(),
                    )
                    .build(),
            )
            .addContent(LayoutElementBuilders.Spacer.Builder().setWidth(dp(6f)).build())
            .addContent(
                LayoutElementBuilders.Text.Builder()
                    .setText(shortName)
                    .setMaxLines(1)
                    .setFontStyle(
                        LayoutElementBuilders.FontStyle.Builder()
                            .setSize(sp(13.5f))
                            .setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD)
                            .setColor(argb(colorTextPrimary))
                            .build(),
                    )
                    .build(),
            )
            .addContent(LayoutElementBuilders.Spacer.Builder().setWidth(dp(6f)).build())
            .addContent(
                LayoutElementBuilders.Box.Builder()
                    .setModifiers(
                        ModifiersBuilders.Modifiers.Builder()
                            .setBackground(
                                ModifiersBuilders.Background.Builder()
                                    .setColor(argb(colorSurface))
                                    .setCorner(
                                        ModifiersBuilders.Corner.Builder()
                                            .setRadius(dp(6f))
                                            .build(),
                                    )
                                    .build(),
                            )
                            .setBorder(
                                ModifiersBuilders.Border.Builder()
                                    .setWidth(dp(1f))
                                    .setColor(argb(colorBorder))
                                    .build(),
                            )
                            .setPadding(
                                ModifiersBuilders.Padding.Builder()
                                    .setStart(dp(6f))
                                    .setEnd(dp(6f))
                                    .setTop(dp(2f))
                                    .setBottom(dp(2f))
                                    .build(),
                            )
                            .build(),
                    )
                    .addContent(
                        LayoutElementBuilders.Text.Builder()
                            .setText(device.osLabel)
                            .setMaxLines(1)
                            .setFontStyle(
                                LayoutElementBuilders.FontStyle.Builder()
                                    .setSize(sp(9f))
                                    .setColor(argb(osColor))
                                    .build(),
                            )
                            .build(),
                    )
                    .build(),
            )
            .build()

        // Center: huge tabular temperature hero + CPU TEMP / BATT TEMP label
        val tempHero = LayoutElementBuilders.Column.Builder()
            .setWidth(wrap())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .addContent(
                LayoutElementBuilders.Text.Builder()
                    .setText(tempValue)
                    .setMaxLines(1)
                    .setFontStyle(
                        LayoutElementBuilders.FontStyle.Builder()
                            .setSize(sp(32f))
                            .setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD)
                            .setColor(argb(tempColor))
                            .build(),
                    )
                    .build(),
            )
            .addContent(
                LayoutElementBuilders.Text.Builder()
                    .setText(tempLabel)
                    .setMaxLines(1)
                    .setFontStyle(
                        LayoutElementBuilders.FontStyle.Builder()
                            .setSize(sp(9.5f))
                            .setColor(argb(colorTextBody))
                            .build(),
                    )
                    .build(),
            )
            .build()

        // Below: two balanced mini-stat pills side by side (FREE RAM & FREE CPU)
        val statsRow = LayoutElementBuilders.Row.Builder()
            .setWidth(expand())
            .setHeight(wrap())
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .addContent(buildMiniStatPill(value = freeRam, label = "FREE RAM"))
            .addContent(LayoutElementBuilders.Spacer.Builder().setWidth(dp(8f)).build())
            .addContent(buildMiniStatPill(value = freeCpu, label = "FREE CPU"))
            .build()

        val heroColumn = LayoutElementBuilders.Column.Builder()
            .setWidth(expand())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .addContent(headerRow)
            .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(dp(6f)).build())
            .addContent(tempHero)
            .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(dp(10f)).build())
            .addContent(statsRow)
            .build()

        // Main circular area taps open WearRigPulseApp (no rectangular card frame)
        return LayoutElementBuilders.Box.Builder()
            .setWidth(expand())
            .setHeight(wrap())
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setClickable(
                        ModifiersBuilders.Clickable.Builder()
                            .setId(CLICK_OPEN_APP)
                            .setOnClick(openAppAction)
                            .build(),
                    )
                    .build(),
            )
            .addContent(heroColumn)
            .build()
    }

    private fun buildMiniStatPill(
        value: String,
        label: String,
    ): LayoutElementBuilders.LayoutElement {
        val col = LayoutElementBuilders.Column.Builder()
            .setWidth(expand())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .addContent(
                LayoutElementBuilders.Text.Builder()
                    .setText(value)
                    .setMaxLines(1)
                    .setFontStyle(
                        LayoutElementBuilders.FontStyle.Builder()
                            .setSize(sp(12.5f))
                            .setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD)
                            .setColor(argb(colorTextPrimary))
                            .build(),
                    )
                    .build(),
            )
            .addContent(
                LayoutElementBuilders.Text.Builder()
                    .setText(label)
                    .setMaxLines(1)
                    .setFontStyle(
                        LayoutElementBuilders.FontStyle.Builder()
                            .setSize(sp(8f))
                            .setColor(argb(colorTextBody))
                            .build(),
                    )
                    .build(),
            )
            .build()

        return LayoutElementBuilders.Box.Builder()
            .setWidth(weight(1f))
            .setHeight(wrap())
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setBackground(
                        ModifiersBuilders.Background.Builder()
                            .setColor(argb(colorSurface))
                            .setCorner(
                                ModifiersBuilders.Corner.Builder()
                                    .setRadius(dp(12f))
                                    .build(),
                            )
                            .build(),
                    )
                    .setBorder(
                        ModifiersBuilders.Border.Builder()
                            .setWidth(dp(1f))
                            .setColor(argb(colorBorder))
                            .build(),
                    )
                    .setPadding(
                        ModifiersBuilders.Padding.Builder()
                            .setStart(dp(6f))
                            .setEnd(dp(6f))
                            .setTop(dp(6f))
                            .setBottom(dp(6f))
                            .build(),
                    )
                    .build(),
            )
            .addContent(col)
            .build()
    }

    private fun buildBottomSwitcher(
        count: Int,
        selectedIndex: Int,
    ): LayoutElementBuilders.LayoutElement {
        val dotsRow = LayoutElementBuilders.Row.Builder()
            .setWidth(wrap())
            .setHeight(wrap())
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)

        for (i in 0 until count) {
            val isSelected = i == selectedIndex
            val dotSize = if (isSelected) 6f else 5f
            dotsRow.addContent(
                LayoutElementBuilders.Box.Builder()
                    .setWidth(dp(dotSize))
                    .setHeight(dp(dotSize))
                    .setModifiers(
                        ModifiersBuilders.Modifiers.Builder()
                            .setBackground(
                                ModifiersBuilders.Background.Builder()
                                    .setColor(argb(if (isSelected) colorAccent else colorBorder))
                                    .setCorner(
                                        ModifiersBuilders.Corner.Builder()
                                            .setRadius(dp(dotSize / 2f))
                                            .build(),
                                    )
                                    .build(),
                            )
                            .build(),
                    )
                    .build(),
            )
            if (i < count - 1) {
                dotsRow.addContent(LayoutElementBuilders.Spacer.Builder().setWidth(dp(5f)).build())
            }
        }

        return LayoutElementBuilders.Row.Builder()
            .setWidth(wrap())
            .setHeight(wrap())
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .addContent(buildArrowChip(symbol = "‹", clickableId = CLICK_PREV_DEVICE))
            .addContent(LayoutElementBuilders.Spacer.Builder().setWidth(dp(10f)).build())
            .addContent(dotsRow.build())
            .addContent(LayoutElementBuilders.Spacer.Builder().setWidth(dp(10f)).build())
            .addContent(buildArrowChip(symbol = "›", clickableId = CLICK_NEXT_DEVICE))
            .build()
    }

    private fun buildArrowChip(
        symbol: String,
        clickableId: String,
    ): LayoutElementBuilders.LayoutElement {
        val loadAction = ActionBuilders.LoadAction.Builder()
            .setRequestState(StateBuilders.State.Builder().build())
            .build()

        return LayoutElementBuilders.Box.Builder()
            .setWidth(dp(34f))
            .setHeight(dp(26f))
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setBackground(
                        ModifiersBuilders.Background.Builder()
                            .setColor(argb(colorSurface))
                            .setCorner(
                                ModifiersBuilders.Corner.Builder()
                                    .setRadius(dp(13f))
                                    .build(),
                            )
                            .build(),
                    )
                    .setBorder(
                        ModifiersBuilders.Border.Builder()
                            .setWidth(dp(1f))
                            .setColor(argb(colorBorder))
                            .build(),
                    )
                    .setClickable(
                        ModifiersBuilders.Clickable.Builder()
                            .setId(clickableId)
                            .setOnClick(loadAction)
                            .build(),
                    )
                    .build(),
            )
            .addContent(
                LayoutElementBuilders.Text.Builder()
                    .setText(symbol)
                    .setMaxLines(1)
                    .setFontStyle(
                        LayoutElementBuilders.FontStyle.Builder()
                            .setSize(sp(15f))
                            .setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD)
                            .setColor(argb(colorTextPrimary))
                            .build(),
                    )
                    .build(),
            )
            .build()
    }

    private fun buildEmptyContent(
        openAppAction: ActionBuilders.LaunchAction,
    ): LayoutElementBuilders.LayoutElement {
        val col = LayoutElementBuilders.Column.Builder()
            .setWidth(expand())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .addContent(
                LayoutElementBuilders.Text.Builder()
                    .setText("RigPulse")
                    .setFontStyle(
                        LayoutElementBuilders.FontStyle.Builder()
                            .setSize(sp(16f))
                            .setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD)
                            .setColor(argb(colorAccent))
                            .build(),
                    )
                    .build(),
            )
            .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(dp(8f)).build())
            .addContent(
                LayoutElementBuilders.Text.Builder()
                    .setText("Open phone app to sync")
                    .setMaxLines(2)
                    .setFontStyle(
                        LayoutElementBuilders.FontStyle.Builder()
                            .setSize(sp(11.5f))
                            .setColor(argb(colorTextBody))
                            .build(),
                    )
                    .build(),
            )
            .build()

        return LayoutElementBuilders.Box.Builder()
            .setWidth(expand())
            .setHeight(wrap())
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setClickable(
                        ModifiersBuilders.Clickable.Builder()
                            .setId(CLICK_OPEN_APP)
                            .setOnClick(openAppAction)
                            .build(),
                    )
                    .build(),
            )
            .addContent(col)
            .build()
    }

    companion object {
        private const val RESOURCES_VERSION = "3"
        private const val CLICK_OPEN_APP = "open_rigpulse_wear"
        private const val CLICK_PREV_DEVICE = "tile_prev_device"
        private const val CLICK_NEXT_DEVICE = "tile_next_device"
    }
}
