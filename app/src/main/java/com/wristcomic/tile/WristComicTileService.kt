package com.wristcomic.tile

import android.graphics.Color
import androidx.concurrent.futures.CallbackToFutureAdapter
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders
import androidx.wear.protolayout.DimensionBuilders
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.material.ChipColors
import androidx.wear.protolayout.material.CompactChip
import androidx.wear.protolayout.material.Text
import androidx.wear.protolayout.material.Typography
import androidx.wear.protolayout.material.layouts.PrimaryLayout
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.ListenableFuture
import com.wristcomic.MainActivity
import com.wristcomic.data.AccentTheme
import com.wristcomic.data.HistoryStore
import com.wristcomic.data.ReadingStatsStore
import com.wristcomic.data.SettingsStore
import java.util.concurrent.TimeUnit

class WristComicTileService : TileService() {

    override fun onTileRequest(
        requestParams: RequestBuilders.TileRequest
    ): ListenableFuture<TileBuilders.Tile> = CallbackToFutureAdapter.getFuture { completer ->
        val latest = runCatching { HistoryStore(this).load().firstOrNull() }.getOrNull()
        val stats = runCatching { ReadingStatsStore(this).load() }.getOrNull()
        val accentTheme = runCatching { SettingsStore(this).load().accentTheme }
            .getOrDefault(AccentTheme.GLACIER)

        val (accentArgb, onAccentArgb) = when (accentTheme) {
            AccentTheme.GLACIER -> Color.parseColor("#0D84FF") to Color.WHITE
            AccentTheme.MINT -> Color.parseColor("#30D158") to Color.parseColor("#06180B")
            AccentTheme.WARM_WHITE -> Color.parseColor("#F5F5F7") to Color.parseColor("#09090B")
        }

        val launchActivity = ActionBuilders.AndroidActivity.Builder()
            .setPackageName(packageName)
            .setClassName(MainActivity::class.java.name)
            .addKeyToExtraMapping(
                MainActivity.EXTRA_RESUME_LATEST,
                ActionBuilders.AndroidBooleanExtra.Builder().setValue(true).build()
            )
            .build()

        val resumeClickable = ModifiersBuilders.Clickable.Builder()
            .setId("wristcomic_resume")
            .setOnClick(
                ActionBuilders.LaunchAction.Builder()
                    .setAndroidActivity(launchActivity)
                    .build()
            )
            .build()

        val titleText = latest?.title?.ifBlank { "腕上漫画" } ?: "极其猫与大肥鱼"
        val subtitleText = when {
            latest != null -> buildString {
                if (latest.chapterTitle.isNotBlank()) {
                    append(latest.chapterTitle)
                    if (latest.pageCount > 0) append(" · ")
                }
                if (latest.pageCount > 0) {
                    append("${latest.page + 1}/${latest.pageCount} 页")
                } else if (isEmpty()) {
                    append("点击继续上次进度")
                }
            }
            stats != null && stats.totalPagesRead > 0 ->
                "累计已读 ${stats.totalPagesRead} 页 · ${stats.totalReadMinutes} 分钟"
            else -> "点击开始腕上阅读"
        }

        val progressRatio = latest?.progress?.coerceIn(0.06f, 1f) ?: 0f
        val barTrackWidthDp = 112f
        val barFillWidthDp = (barTrackWidthDp * progressRatio).coerceIn(8f, barTrackWidthDp)

        val contentColumn = LayoutElementBuilders.Column.Builder()
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setClickable(resumeClickable)
                    .build()
            )
            .addContent(
                Text.Builder(this, titleText)
                    .setTypography(Typography.TYPOGRAPHY_TITLE3)
                    .setColor(ColorBuilders.argb(Color.WHITE))
                    .setMaxLines(2)
                    .build()
            )
            .addContent(
                LayoutElementBuilders.Spacer.Builder()
                    .setHeight(DimensionBuilders.dp(4f))
                    .build()
            )
            .addContent(
                Text.Builder(this, subtitleText)
                    .setTypography(Typography.TYPOGRAPHY_CAPTION1)
                    .setColor(ColorBuilders.argb(Color.parseColor("#B0B3B8")))
                    .setMaxLines(1)
                    .build()
            )

        if (latest != null && latest.pageCount > 0) {
            contentColumn
                .addContent(
                    LayoutElementBuilders.Spacer.Builder()
                        .setHeight(DimensionBuilders.dp(8f))
                        .build()
                )
                .addContent(
                    LayoutElementBuilders.Box.Builder()
                        .setWidth(DimensionBuilders.dp(barTrackWidthDp))
                        .setHeight(DimensionBuilders.dp(5f))
                        .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_START)
                        .setModifiers(
                            ModifiersBuilders.Modifiers.Builder()
                                .setBackground(
                                    ModifiersBuilders.Background.Builder()
                                        .setColor(ColorBuilders.argb(Color.parseColor("#2C2C2E")))
                                        .setCorner(
                                            ModifiersBuilders.Corner.Builder()
                                                .setRadius(DimensionBuilders.dp(3f))
                                                .build()
                                        )
                                        .build()
                                )
                                .build()
                        )
                        .addContent(
                            LayoutElementBuilders.Box.Builder()
                                .setWidth(DimensionBuilders.dp(barFillWidthDp))
                                .setHeight(DimensionBuilders.dp(5f))
                                .setModifiers(
                                    ModifiersBuilders.Modifiers.Builder()
                                        .setBackground(
                                            ModifiersBuilders.Background.Builder()
                                                .setColor(ColorBuilders.argb(accentArgb))
                                                .setCorner(
                                                    ModifiersBuilders.Corner.Builder()
                                                        .setRadius(DimensionBuilders.dp(3f))
                                                        .build()
                                                )
                                                .build()
                                        )
                                        .build()
                                )
                                .build()
                        )
                        .build()
                )
        }

        val chipLabel = if (latest != null) "继续阅读" else "打开书架"
        val layout = PrimaryLayout.Builder(requestParams.deviceConfiguration)
            .setResponsiveContentInsetEnabled(true)
            .setPrimaryLabelTextContent(
                Text.Builder(this, "腕上漫画")
                    .setTypography(Typography.TYPOGRAPHY_CAPTION1)
                    .setColor(ColorBuilders.argb(accentArgb))
                    .setMaxLines(1)
                    .build()
            )
            .setContent(contentColumn.build())
            .setPrimaryChipContent(
                CompactChip.Builder(this, chipLabel, resumeClickable, requestParams.deviceConfiguration)
                    .setChipColors(ChipColors(accentArgb, onAccentArgb))
                    .build()
            )
            .build()

        val tile = TileBuilders.Tile.Builder()
            .setResourcesVersion(RESOURCES_VERSION)
            .setFreshnessIntervalMillis(TimeUnit.HOURS.toMillis(1))
            .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(layout))
            .build()

        completer.set(tile)
        "WristComicTileRequest"
    }

    override fun onTileResourcesRequest(
        requestParams: RequestBuilders.ResourcesRequest
    ): ListenableFuture<ResourceBuilders.Resources> = CallbackToFutureAdapter.getFuture { completer ->
        completer.set(
            ResourceBuilders.Resources.Builder()
                .setVersion(RESOURCES_VERSION)
                .build()
        )
        "WristComicTileResources"
    }

    private companion object {
        const val RESOURCES_VERSION = "1"
    }
}
