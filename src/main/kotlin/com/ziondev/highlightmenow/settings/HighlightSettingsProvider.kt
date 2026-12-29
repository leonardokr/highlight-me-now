package com.ziondev.highlightmenow.settings

// Rendering sees immutable values; mutable XML beans remain confined to settings.
data class PatternDefinition(val pattern: String, val color: String, val background: String, val caseSensitive: Boolean)
data class HighlightConfiguration(val patterns: List<PatternDefinition>, val highlightEntireLine: Boolean)

fun interface HighlightSettingsProvider {
    fun snapshot(): HighlightConfiguration
}

object ApplicationHighlightSettingsProvider : HighlightSettingsProvider {
    override fun snapshot(): HighlightConfiguration = HighlightSettingsState.getInstance().snapshot()
}
