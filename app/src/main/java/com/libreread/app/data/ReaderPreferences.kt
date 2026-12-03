package com.libreread.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ReaderThemeMode(val label: String) {
    DAY("Day"),
    NIGHT("Night"),
    SEPIA("Sepia"),
    TWILIGHT("Twilight"),
    CONSOLE("Console")
}

enum class ScrollNavigationMode(val label: String) {
    VERTICAL_SCROLL("Vertical Scroll"),
    HORIZONTAL_FLIP("Horizontal Flip")
}

enum class OrientationLockMode(val label: String) {
    AUTO("Auto"),
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape")
}

enum class TextAlignmentMode(val label: String) {
    LEFT("Left"),
    JUSTIFY("Justify"),
    CENTER("Center")
}

data class ReaderSettings(
    val themeMode: ReaderThemeMode = ReaderThemeMode.DAY,
    val fontFamilyName: String = "System Default",
    val customFontPath: String? = null,
    val fontSizeSp: Float = 18f,
    val fontWeight: Int = 400, // 300..700 boldness
    val lineHeightMultiplier: Float = 1.5f,
    val paragraphIndentDp: Float = 16f,
    val textAlignment: TextAlignmentMode = TextAlignmentMode.LEFT,
    val hyphenationEnabled: Boolean = true,
    val brightnessLevel: Float = 0.5f, // -0.75f..1.0f (< 0 activates sub-minimum dark dimmer overlay)
    val scrollMode: ScrollNavigationMode = ScrollNavigationMode.VERTICAL_SCROLL,
    val orientationLock: OrientationLockMode = OrientationLockMode.AUTO,
    val pdfAutoCropMargins: Boolean = true,
    val pdfSingleColumnSplit: Boolean = false,
    val pdfMarginDp: Float = 4f,
    val ttsSpeed: Float = 1.0f,
    val ttsPitch: Float = 1.0f,
    val isGridView: Boolean = false,
    val sortOrder: LibrarySortOrder = LibrarySortOrder.LAST_READ
)

class ReaderPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("libreread_prefs", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<ReaderSettings> = _settings.asStateFlow()

    private fun load(): ReaderSettings = ReaderSettings(
        themeMode = runCatching {
            ReaderThemeMode.valueOf(prefs.getString("theme", ReaderThemeMode.DAY.name)!!)
        }.getOrDefault(ReaderThemeMode.DAY),
        fontFamilyName = prefs.getString("font_family", "System Default") ?: "System Default",
        customFontPath = prefs.getString("custom_font_path", null),
        fontSizeSp = prefs.getFloat("font_size", 18f),
        fontWeight = prefs.getInt("font_weight", 400),
        lineHeightMultiplier = prefs.getFloat("line_height", 1.5f),
        paragraphIndentDp = prefs.getFloat("indent_dp", 16f),
        textAlignment = runCatching {
            TextAlignmentMode.valueOf(prefs.getString("text_align", TextAlignmentMode.LEFT.name)!!)
        }.getOrDefault(TextAlignmentMode.LEFT),
        hyphenationEnabled = prefs.getBoolean("hyphenation", true),
        brightnessLevel = prefs.getFloat("brightness", 0.5f),
        scrollMode = runCatching {
            ScrollNavigationMode.valueOf(prefs.getString("scroll_mode", ScrollNavigationMode.VERTICAL_SCROLL.name)!!)
        }.getOrDefault(ScrollNavigationMode.VERTICAL_SCROLL),
        orientationLock = runCatching {
            OrientationLockMode.valueOf(prefs.getString("orientation", OrientationLockMode.AUTO.name)!!)
        }.getOrDefault(OrientationLockMode.AUTO),
        pdfAutoCropMargins = prefs.getBoolean("pdf_crop", true),
        pdfSingleColumnSplit = prefs.getBoolean("pdf_split", false),
        pdfMarginDp = prefs.getFloat("pdf_margin", 4f),
        ttsSpeed = prefs.getFloat("tts_speed", 1.0f),
        ttsPitch = prefs.getFloat("tts_pitch", 1.0f),
        isGridView = prefs.getBoolean("grid_view", false),
        sortOrder = runCatching {
            LibrarySortOrder.valueOf(prefs.getString("sort_order", LibrarySortOrder.LAST_READ.name)!!)
        }.getOrDefault(LibrarySortOrder.LAST_READ)
    )

    fun update(transform: (ReaderSettings) -> ReaderSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.edit()
            .putString("theme", next.themeMode.name)
            .putString("font_family", next.fontFamilyName)
            .putString("custom_font_path", next.customFontPath)
            .putFloat("font_size", next.fontSizeSp)
            .putInt("font_weight", next.fontWeight)
            .putFloat("line_height", next.lineHeightMultiplier)
            .putFloat("indent_dp", next.paragraphIndentDp)
            .putString("text_align", next.textAlignment.name)
            .putBoolean("hyphenation", next.hyphenationEnabled)
            .putFloat("brightness", next.brightnessLevel)
            .putString("scroll_mode", next.scrollMode.name)
            .putString("orientation", next.orientationLock.name)
            .putBoolean("pdf_crop", next.pdfAutoCropMargins)
            .putBoolean("pdf_split", next.pdfSingleColumnSplit)
            .putFloat("pdf_margin", next.pdfMarginDp)
            .putFloat("tts_speed", next.ttsSpeed)
            .putFloat("tts_pitch", next.ttsPitch)
            .putBoolean("grid_view", next.isGridView)
            .putString("sort_order", next.sortOrder.name)
            .apply()
    }
}
