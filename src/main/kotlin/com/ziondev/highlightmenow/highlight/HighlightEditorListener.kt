package com.ziondev.highlightmenow.highlight

import com.ziondev.highlightmenow.settings.HighlightSettingsState
import com.ziondev.highlightmenow.settings.HighlightPattern
import com.intellij.openapi.editor.EditorFactory
import com.intellij.openapi.util.Key
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.event.DocumentEvent
import com.intellij.openapi.editor.event.DocumentListener
import com.intellij.openapi.editor.event.EditorFactoryEvent
import com.intellij.openapi.editor.event.EditorFactoryListener
import com.intellij.openapi.editor.markup.HighlighterLayer
import com.intellij.openapi.editor.markup.HighlighterTargetArea
import com.intellij.openapi.editor.markup.TextAttributes
import com.ziondev.highlightmenow.util.HighlightColors

class HighlightEditorListener : EditorFactoryListener {
    companion object {
        private val DOCUMENT_LISTENER_KEY = Key.create<DocumentListener>("HighlightMeNow.documentListener")

        fun refreshOpenEditors() {
            val listener = HighlightEditorListener()
            EditorFactory.getInstance().allEditors.filterNot { it.isDisposed }.forEach(listener::applyHighlights)
        }

    }

    private var cachedPatterns: List<HighlightPattern> = emptyList()
    private var compiledPatterns: List<Regex?> = emptyList()

    override fun editorCreated(event: EditorFactoryEvent) {
        val editor = event.editor
        applyHighlights(editor)

        val listener = object : DocumentListener {
            override fun documentChanged(event: DocumentEvent) {
                applyHighlights(editor)
            }
        }
        editor.putUserData(DOCUMENT_LISTENER_KEY, listener)
        editor.document.addDocumentListener(listener)
    }

    override fun editorReleased(event: EditorFactoryEvent) {
        val editor = event.editor
        editor.getUserData(DOCUMENT_LISTENER_KEY)?.let(editor.document::removeDocumentListener)
        editor.putUserData(DOCUMENT_LISTENER_KEY, null)
    }

    private fun applyHighlights(editor: Editor) {
        if (editor.isDisposed) return
        val markupModel = editor.markupModel
        val document = editor.document
        val text = document.text

        // Remove old highlights from this plugin
        markupModel.allHighlighters
            .filter { it.getUserData(HIGHLIGHT_KEY) == true }
            .forEach { markupModel.removeHighlighter(it) }

        val state = HighlightSettingsState.getInstance()
        val patterns = state.patterns
        val highlightEntireLine = state.highlightEntireLine

        if (patterns.isEmpty() || text.isEmpty()) return

        val highlightedLines = mutableSetOf<Int>()

        if (cachedPatterns != patterns) {
            cachedPatterns = patterns.map { it.copy() }
            compiledPatterns = patterns.map { item ->
                if (item.pattern.isEmpty()) null else try {
                    Regex(item.pattern, if (item.caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE))
                } catch (_: java.util.regex.PatternSyntaxException) {
                    null
                }
            }
        }

        for ((index, item) in patterns.withIndex()) {
            val regex = compiledPatterns[index] ?: continue
            val bgColor = HighlightColors.parse(item.background)
            val fgColor = HighlightColors.parse(item.color)
            if (bgColor == null && fgColor == null) continue

            for (match in regex.findAll(text)) {
                val matchStart = match.range.first
                val matchEnd = match.range.last + 1

                if (matchStart >= text.length) continue

                val lineNumber = document.getLineNumber(matchStart)
                // Highlight line background (entire line or just text content)
                if (bgColor != null && lineNumber !in highlightedLines) {
                    val lineStart = document.getLineStartOffset(lineNumber)
                    val lineEnd = document.getLineEndOffset(lineNumber)
                    val lineText = document.getText(com.intellij.openapi.util.TextRange(lineStart, lineEnd))

                    val (bgStart, bgEnd) = if (highlightEntireLine) {
                        lineStart to lineEnd
                    } else {
                        // Find first and last non-whitespace characters
                        val firstNonWhitespace = lineText.indexOfFirst { !it.isWhitespace() }
                        val lastNonWhitespace = lineText.indexOfLast { !it.isWhitespace() }
                        if (firstNonWhitespace >= 0 && lastNonWhitespace >= 0) {
                            (lineStart + firstNonWhitespace) to (lineStart + lastNonWhitespace + 1)
                        } else {
                            lineStart to lineEnd
                        }
                    }

                    val lineAttrs = TextAttributes().apply {
                        backgroundColor = bgColor
                    }

                    val targetArea = if (highlightEntireLine) {
                        HighlighterTargetArea.LINES_IN_RANGE
                    } else {
                        HighlighterTargetArea.EXACT_RANGE
                    }

                    val highlighter = markupModel.addRangeHighlighter(
                        bgStart, bgEnd,
                        HighlighterLayer.SELECTION - 1,
                        lineAttrs,
                        targetArea
                    )
                    highlighter.putUserData(HIGHLIGHT_KEY, true)
                    highlightedLines.add(lineNumber)
                }

                // Highlight matched text with foreground color
                val textAttrs = TextAttributes().apply {
                    backgroundColor = bgColor
                    foregroundColor = fgColor ?: if (bgColor != null) HighlightColors.contrast(bgColor) else null
                }

                val highlighter = markupModel.addRangeHighlighter(
                    matchStart, matchEnd,
                    HighlighterLayer.SELECTION,
                    textAttrs,
                    HighlighterTargetArea.EXACT_RANGE
                )
                highlighter.putUserData(HIGHLIGHT_KEY, true)
            }
        }
    }

}

private val HIGHLIGHT_KEY = com.intellij.openapi.util.Key.create<Boolean>("HighlightMeNow")
