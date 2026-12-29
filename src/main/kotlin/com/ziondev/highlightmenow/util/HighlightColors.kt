package com.ziondev.highlightmenow.util

import com.intellij.ui.ColorUtil
import java.awt.Color
import kotlin.math.pow

object HighlightColors {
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
            val normalized = channel / 255.0
            return if (normalized <= 0.04045) normalized / 12.92
            else ((normalized + 0.055) / 1.055).pow(2.4)
        }
        val luminance = 0.2126 * linear(background.red) +
            0.7152 * linear(background.green) + 0.0722 * linear(background.blue)
        // Choose the foreground with the greater WCAG contrast ratio.
        val blackContrast = (luminance + 0.05) / 0.05
        val whiteLuminance = linear(SOFT_WHITE.red)
        val whiteContrast = (whiteLuminance + 0.05) / (luminance + 0.05)
        return if (blackContrast >= whiteContrast) Color.BLACK else SOFT_WHITE
    }
}
