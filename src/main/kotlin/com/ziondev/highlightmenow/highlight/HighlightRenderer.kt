package com.ziondev.highlightmenow.highlight

import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.markup.HighlighterLayer
import com.intellij.openapi.editor.markup.HighlighterTargetArea
import com.intellij.openapi.editor.markup.TextAttributes
import com.intellij.openapi.util.Key

fun interface HighlightRenderer {
    fun render(editor: Editor, highlights: List<HighlightSpan>)
}

class MarkupHighlightRenderer : HighlightRenderer {
    override fun render(editor: Editor, highlights: List<HighlightSpan>) {
        if (editor.isDisposed) return
        val model = editor.markupModel
        model.allHighlighters.filter { it.getUserData(HIGHLIGHT_KEY) == true }.forEach(model::removeHighlighter)
        for (span in highlights) {
            val attributes = TextAttributes().apply {
                backgroundColor = span.background
                foregroundColor = span.foreground
            }
            val target = if (span.entireLine) HighlighterTargetArea.LINES_IN_RANGE else HighlighterTargetArea.EXACT_RANGE
            model.addRangeHighlighter(span.start, span.end,
                if (span.lineBackground) HighlighterLayer.SELECTION - 1 else HighlighterLayer.SELECTION,
                attributes, target).putUserData(HIGHLIGHT_KEY, true)
        }
    }

    companion object {
        private val HIGHLIGHT_KEY = Key.create<Boolean>("HighlightMeNow")
    }
}
