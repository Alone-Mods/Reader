package com.readerv1.app.core.designsystem

import android.content.Context

class ThemePreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): GlassConfig {
        val presetName = prefs.getString(KEY_PRESET, ThemePreset.VOID_GLOW.name)
        val preset = runCatching { ThemePreset.valueOf(presetName.orEmpty()) }
            .getOrDefault(ThemePreset.VOID_GLOW)
        val qualityName = prefs.getString(KEY_QUALITY, ImageQuality.MAX.name)
        val quality = runCatching { ImageQuality.valueOf(qualityName.orEmpty()) }
            .getOrDefault(ImageQuality.MAX)
        return GlassConfig(
            intensity = prefs.getFloat(KEY_INTENSITY, 0.85f),
            glowEnabled = prefs.getBoolean(KEY_GLOW, true),
            useOrvBlueSystemDialogs = prefs.getBoolean(KEY_ORV_BLUE, true),
            themePreset = preset,
            amoledBlack = prefs.getBoolean(KEY_AMOLED, true),
            imageQuality = quality,
        )
    }

    fun save(config: GlassConfig) {
        prefs.edit()
            .putFloat(KEY_INTENSITY, config.intensity)
            .putBoolean(KEY_GLOW, config.glowEnabled)
            .putBoolean(KEY_ORV_BLUE, config.useOrvBlueSystemDialogs)
            .putString(KEY_PRESET, config.themePreset.name)
            .putBoolean(KEY_AMOLED, config.amoledBlack)
            .putString(KEY_QUALITY, config.imageQuality.name)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "readerv1_theme_prefs"
        private const val KEY_INTENSITY = "glass_intensity"
        private const val KEY_GLOW = "glow_enabled"
        private const val KEY_ORV_BLUE = "orv_blue_dialogs"
        private const val KEY_PRESET = "theme_preset"
        private const val KEY_AMOLED = "amoled_black"
        private const val KEY_QUALITY = "image_quality"
    }
}
