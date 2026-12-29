package com.ziondev.highlightmenow.util

import junit.framework.TestCase
import java.awt.Color

class HighlightColorsTest : TestCase() {
    fun testParsingSupportsWhitespaceOptionalHashAndFallback() {
        assertEquals(Color.RED, HighlightColors.parse(" FF0000 "))
        assertEquals(Color.RED, HighlightColors.parse("#FF0000"))
        assertNull(HighlightColors.parse("invalid"))
        assertEquals(Color.WHITE, HighlightColors.parse("", Color.WHITE))
    }

    fun testContrastUsesReadableForegroundForDarkAndBrightBackgrounds() {
        assertEquals(Color.BLACK, HighlightColors.contrast(Color.WHITE))
        assertEquals(Color(240, 240, 240), HighlightColors.contrast(Color.BLACK))
        assertEquals(Color.BLACK, HighlightColors.contrast(Color.YELLOW))
    }
}
