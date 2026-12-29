package com.ziondev.highlightmenow.util

import com.intellij.ui.ColorUtil
import java.awt.Color
import kotlin.math.pow

object HighlightColors {
    private const val CHANNEL_MAX = 255.0
    private const val SRGB_THRESHOLD = 0.04045
    private const val SRGB_LINEAR_DIVISOR = 12.92
    private const val SRGB_OFFSET = 0.055
    private const val SRGB_SCALE = 1.055
    private const val SRGB_EXPONENT = 2.4
    private const val RED_LUMINANCE_WEIGHT = 0.2126
    private const val GREEN_LUMINANCE_WEIGHT = 0.7152
    private const val BLUE_LUMINANCE_WEIGHT = 0.0722
    private const val CONTRAST_OFFSET = 0.05
    private val SOFT_WHITE = Color(240, 240, 240)

    fun parse(value: String, fallback: Color? = null): Color? {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return fallback
        return try {
            ColorUtil.fromHex(if (trimmed.startsWith("#")) trimmed else "#$trimmed")
        } catch (_: IllegalArgumentException) {
            fallback
        }
    }

    // WCAG relative luminance: linearize sRGB before weighting each channel.
    fun contrast(background: Color): Color {
        fun linear(channel: Int): Double {
            val normalized = channel / CHANNEL_MAX
            return if (normalized <= SRGB_THRESHOLD) normalized / SRGB_LINEAR_DIVISOR
            else ((normalized + SRGB_OFFSET) / SRGB_SCALE).pow(SRGB_EXPONENT)
        }
        val luminance = RED_LUMINANCE_WEIGHT * linear(background.red) +
            GREEN_LUMINANCE_WEIGHT * linear(background.green) + BLUE_LUMINANCE_WEIGHT * linear(background.blue)
        // Choose the foreground with the greater WCAG contrast ratio.
        val blackContrast = (luminance + CONTRAST_OFFSET) / CONTRAST_OFFSET
        val whiteLuminance = linear(SOFT_WHITE.red)
        val whiteContrast = (whiteLuminance + CONTRAST_OFFSET) / (luminance + CONTRAST_OFFSET)
        return if (blackContrast >= whiteContrast) Color.BLACK else SOFT_WHITE
    }
}
