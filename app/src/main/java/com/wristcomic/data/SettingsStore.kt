package com.wristcomic.data

import android.content.Context
import com.wristcomic.data.remote.CopyMangaApi

enum class ReadingDirection { LTR, RTL }

enum class ReadingMode { CONTINUOUS, PAGED }

enum class PageFitMode { FIT_SCREEN, FIT_WIDTH }

enum class AccentTheme(val label: String) {
    GLACIER("澎湃蓝"),
    MINT("翡翠绿"),
    WARM_WHITE("极简白")
}

enum class ReaderBackground(val label: String) {
    OLED_BLACK("纯黑"),
    SOFT_GRAY("护眼灰")
}

data class ReaderSettings(
    val direction: ReadingDirection = ReadingDirection.LTR,
    val readingMode: ReadingMode = ReadingMode.CONTINUOUS,
    val pageFitMode: PageFitMode = PageFitMode.FIT_WIDTH,
    val keepScreenOn: Boolean = true,
    val showHints: Boolean = true,
    val animations: Boolean = true,
    val haptics: Boolean = true,
    val betaUpdates: Boolean = false,
    val useUpdateMirror: Boolean = true,
    val readerBrightness: Float = -1f,
    val nightInvert: Boolean = false,
    val warmFilter: Float = 0f,
    val autoCropMargins: Boolean = false,
    val autoScrollSpeed: Int = 0,
    val wristFlip: Boolean = false,
    val disguiseWatch: Boolean = true,
    val accentTheme: AccentTheme = AccentTheme.GLACIER,
    val readerBackground: ReaderBackground = ReaderBackground.OLED_BLACK
)

class SettingsStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("reader_settings", Context.MODE_PRIVATE)

    fun load(): ReaderSettings = ReaderSettings(
        direction = runCatching {
            ReadingDirection.valueOf(prefs.getString(KEY_DIRECTION, null) ?: ReadingDirection.LTR.name)
        }.getOrDefault(ReadingDirection.LTR),
        readingMode = runCatching {
            ReadingMode.valueOf(prefs.getString(KEY_READING_MODE, null) ?: ReadingMode.CONTINUOUS.name)
        }.getOrDefault(ReadingMode.CONTINUOUS),
        pageFitMode = runCatching {
            PageFitMode.valueOf(prefs.getString(KEY_PAGE_FIT_MODE, null) ?: PageFitMode.FIT_WIDTH.name)
        }.getOrDefault(PageFitMode.FIT_WIDTH),
        keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, true),
        showHints = prefs.getBoolean(KEY_HINTS, true),
        animations = prefs.getBoolean(KEY_ANIMATIONS, true),
        haptics = prefs.getBoolean(KEY_HAPTICS, true),
        betaUpdates = prefs.getBoolean(KEY_BETA_UPDATES, false),
        useUpdateMirror = prefs.getBoolean(KEY_UPDATE_MIRROR, true),
        readerBrightness = prefs.getFloat(KEY_READER_BRIGHTNESS, -1f),
        nightInvert = prefs.getBoolean(KEY_NIGHT_INVERT, false),
        warmFilter = prefs.getFloat(KEY_WARM_FILTER, 0f).coerceIn(0f, 1f),
        autoCropMargins = prefs.getBoolean(KEY_AUTO_CROP, false),
        autoScrollSpeed = prefs.getInt(KEY_AUTO_SCROLL, 0).coerceIn(0, 3),
        wristFlip = prefs.getBoolean(KEY_WRIST_FLIP, false),
        disguiseWatch = prefs.getBoolean(KEY_DISGUISE_WATCH, true),
        accentTheme = runCatching {
            AccentTheme.valueOf(prefs.getString(KEY_ACCENT_THEME, null) ?: AccentTheme.GLACIER.name)
        }.getOrDefault(AccentTheme.GLACIER),
        readerBackground = runCatching {
            ReaderBackground.valueOf(prefs.getString(KEY_READER_BG, null) ?: ReaderBackground.OLED_BLACK.name)
        }.getOrDefault(ReaderBackground.OLED_BLACK)
    )

    var direction: ReadingDirection
        get() = load().direction
        set(value) = prefs.edit().putString(KEY_DIRECTION, value.name).apply()

    var readingMode: ReadingMode
        get() = load().readingMode
        set(value) = prefs.edit().putString(KEY_READING_MODE, value.name).apply()

    var pageFitMode: PageFitMode
        get() = load().pageFitMode
        set(value) = prefs.edit().putString(KEY_PAGE_FIT_MODE, value.name).apply()

    var keepScreenOn: Boolean
        get() = load().keepScreenOn
        set(value) = prefs.edit().putBoolean(KEY_KEEP_SCREEN_ON, value).apply()

    var showHints: Boolean
        get() = load().showHints
        set(value) = prefs.edit().putBoolean(KEY_HINTS, value).apply()

    var animations: Boolean
        get() = load().animations
        set(value) = prefs.edit().putBoolean(KEY_ANIMATIONS, value).apply()

    var haptics: Boolean
        get() = load().haptics
        set(value) = prefs.edit().putBoolean(KEY_HAPTICS, value).apply()

    var betaUpdates: Boolean
        get() = load().betaUpdates
        set(value) = prefs.edit().putBoolean(KEY_BETA_UPDATES, value).apply()

    var useUpdateMirror: Boolean
        get() = load().useUpdateMirror
        set(value) = prefs.edit().putBoolean(KEY_UPDATE_MIRROR, value).apply()

    var readerBrightness: Float
        get() = load().readerBrightness
        set(value) = prefs.edit().putFloat(KEY_READER_BRIGHTNESS, value).apply()

    var nightInvert: Boolean
        get() = load().nightInvert
        set(value) = prefs.edit().putBoolean(KEY_NIGHT_INVERT, value).apply()

    var warmFilter: Float
        get() = load().warmFilter
        set(value) = prefs.edit().putFloat(KEY_WARM_FILTER, value.coerceIn(0f, 1f)).apply()

    var autoCropMargins: Boolean
        get() = load().autoCropMargins
        set(value) = prefs.edit().putBoolean(KEY_AUTO_CROP, value).apply()

    var autoScrollSpeed: Int
        get() = load().autoScrollSpeed
        set(value) = prefs.edit().putInt(KEY_AUTO_SCROLL, value.coerceIn(0, 3)).apply()

    var wristFlip: Boolean
        get() = load().wristFlip
        set(value) = prefs.edit().putBoolean(KEY_WRIST_FLIP, value).apply()

    var disguiseWatch: Boolean
        get() = load().disguiseWatch
        set(value) = prefs.edit().putBoolean(KEY_DISGUISE_WATCH, value).apply()

    var accentTheme: AccentTheme
        get() = load().accentTheme
        set(value) = prefs.edit().putString(KEY_ACCENT_THEME, value.name).apply()

    var readerBackground: ReaderBackground
        get() = load().readerBackground
        set(value) = prefs.edit().putString(KEY_READER_BG, value.name).apply()

    var apiBase: String
        get() {
            if (!prefs.getBoolean(KEY_API_MIGRATED_COPY5000, false)) {
                val saved = prefs.getString(KEY_API_BASE, null)?.trim().orEmpty()
                val editor = prefs.edit().putBoolean(KEY_API_MIGRATED_COPY5000, true)
                if (saved.isBlank() ||
                    saved.equals("https://api.copy4000.com", ignoreCase = true) ||
                    saved.equals("https://www.copy4000.com", ignoreCase = true) ||
                    saved.equals("https://api.mangacopy.com", ignoreCase = true) ||
                    saved.equals("https://www.mangacopy.com", ignoreCase = true)
                ) {
                    editor.putString(KEY_API_BASE, CopyMangaApi.DEFAULT_API_BASE)
                }
                editor.apply()
            }
            return prefs.getString(KEY_API_BASE, null)?.takeIf { it.isNotBlank() } ?: CopyMangaApi.DEFAULT_API_BASE
        }
        set(value) = prefs.edit()
            .putBoolean(KEY_API_MIGRATED_COPY5000, true)
            .putString(KEY_API_BASE, value.trim().ifBlank { CopyMangaApi.DEFAULT_API_BASE })
            .apply()

    private companion object {
        const val KEY_DIRECTION = "direction"
        const val KEY_READING_MODE = "reading_mode"
        const val KEY_PAGE_FIT_MODE = "page_fit_mode"
        const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        const val KEY_HINTS = "show_hints"
        const val KEY_ANIMATIONS = "animations"
        const val KEY_HAPTICS = "haptics"
        const val KEY_BETA_UPDATES = "beta_updates"
        const val KEY_UPDATE_MIRROR = "update_mirror"
        const val KEY_READER_BRIGHTNESS = "reader_brightness"
        const val KEY_NIGHT_INVERT = "night_invert"
        const val KEY_WARM_FILTER = "warm_filter"
        const val KEY_AUTO_CROP = "auto_crop_margins"
        const val KEY_AUTO_SCROLL = "auto_scroll_speed"
        const val KEY_WRIST_FLIP = "wrist_flip"
        const val KEY_DISGUISE_WATCH = "disguise_watch"
        const val KEY_ACCENT_THEME = "accent_theme"
        const val KEY_READER_BG = "reader_background"
        const val KEY_API_BASE = "copymanga_api_base"
        const val KEY_API_MIGRATED_COPY5000 = "copymanga_api_migrated_copy5000"
    }
}
