package com.ziondev.highlightmenow.highlight

import com.intellij.openapi.progress.ProgressManager
import com.ziondev.highlightmenow.settings.HighlightConfiguration
import com.ziondev.highlightmenow.settings.PatternDefinition
import com.ziondev.highlightmenow.util.HighlightColors
import java.awt.Color
import java.util.regex.PatternSyntaxException

data class HighlightSpan(
    val start: Int, val end: Int, val background: Color?, val foreground: Color? = null,
    val lineBackground: Boolean = false, val entireLine: Boolean = false
)

class HighlightMatchFinder {
    private var cachedPatterns: List<PatternDefinition> = emptyList()
    private var cachedRegexes: List<Regex?> = emptyList()

    @Synchronized
    private fun compiled(patterns: List<PatternDefinition>): List<Regex?> {
        if (cachedPatterns != patterns) {
            val regexes = patterns.map { item ->
                if (item.pattern.isEmpty()) null else try {
                    Regex(item.pattern, if (item.caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE))
                } catch (_: PatternSyntaxException) { null }
            }
            cachedPatterns = patterns.toList()
            cachedRegexes = regexes
        }
        return cachedRegexes
    }

    fun find(text: CharSequence, settings: HighlightConfiguration): List<HighlightSpan> {
        if (text.isEmpty()) return emptyList()
        val input = CancellableText(text)
        val result = mutableListOf<HighlightSpan>()
        val highlightedLines = mutableSetOf<Int>()
        val regexes = compiled(settings.patterns)
        for ((index, item) in settings.patterns.withIndex()) {
            ProgressManager.checkCanceled()
            val regex = regexes[index] ?: continue
            val background = HighlightColors.parse(item.background)
            val foreground = HighlightColors.parse(item.color)
            if (background == null && foreground == null) continue
            for (match in regex.findAll(input)) {
                ProgressManager.checkCanceled()
                val start = match.range.first
                val end = match.range.last + 1
                if (start >= text.length || end <= start) continue
                val lineStart = input.lastIndexOf('\n', start - 1) + 1
                var lineEnd = input.indexOf('\n', start).let { if (it < 0) input.length else it }
                if (lineEnd > lineStart && input[lineEnd - 1] == '\r') lineEnd--
                if (background != null && highlightedLines.add(lineStart)) {
                    var backgroundStart = lineStart
                    var backgroundEnd = lineEnd
                    if (!settings.highlightEntireLine) {
                        while (backgroundStart < backgroundEnd && input[backgroundStart].isWhitespace()) backgroundStart++
                        while (backgroundEnd > backgroundStart && input[backgroundEnd - 1].isWhitespace()) backgroundEnd--
                    }
                    result.add(HighlightSpan(backgroundStart, backgroundEnd, background,
                        lineBackground = true, entireLine = settings.highlightEntireLine))
                }
                result.add(HighlightSpan(start, end, background,
                    foreground ?: background?.let(HighlightColors::contrast)))
            }
        }
        return result
    }
}

// Regex engines call charAt during backtracking, allowing obsolete work to cancel.
private class CancellableText(private val delegate: CharSequence) : CharSequence {
    override val length: Int get() = delegate.length
    override fun get(index: Int): Char {
        ProgressManager.checkCanceled()
        return delegate[index]
    }
    override fun subSequence(startIndex: Int, endIndex: Int): CharSequence =
        CancellableText(delegate.subSequence(startIndex, endIndex))
    override fun toString(): String = delegate.toString()
}
