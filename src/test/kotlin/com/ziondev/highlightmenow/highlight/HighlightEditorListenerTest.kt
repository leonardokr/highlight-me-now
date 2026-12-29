package com.ziondev.highlightmenow.highlight

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.editor.EditorFactory
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.ziondev.highlightmenow.settings.HighlightPattern
import com.ziondev.highlightmenow.settings.HighlightSettingsConfigurable
import com.ziondev.highlightmenow.settings.HighlightSettingsState
import java.awt.Color
import java.awt.Container
import javax.swing.JTable
import javax.swing.JTextField

class HighlightEditorListenerTest : BasePlatformTestCase() {
    private var savedPatterns = mutableListOf<HighlightPattern>()
    private var savedEntireLine = true

    override fun setUp() {
        super.setUp()
        val state = HighlightSettingsState.getInstance()
        savedPatterns = state.patterns.map { it.copy() }.toMutableList()
        savedEntireLine = state.highlightEntireLine
        state.patterns = mutableListOf(HighlightPattern("TODO", "#000000", "#FFFF00"))
        state.highlightEntireLine = false
    }

    override fun tearDown() {
        try {
            val state = HighlightSettingsState.getInstance()
            state.patterns = savedPatterns
            state.highlightEntireLine = savedEntireLine
        } finally {
            super.tearDown()
        }
    }

    fun testHighlightRangesAndTypingAfterSplitEditorIsClosed() {
        val factory = EditorFactory.getInstance()
        val document = factory.createDocument("  TODO: work  ")
        val first = factory.createEditor(document, project)
        val second = factory.createEditor(document, project)
        try {
            val background = second.markupModel.allHighlighters.first {
                it.textAttributes?.backgroundColor == Color.YELLOW && it.startOffset == 2 && it.endOffset == 12
            }
            assertNotNull(background)
            factory.releaseEditor(first)
            WriteCommandAction.runWriteCommandAction(project) { document.setText("  TODO: next  ") }
            assertTrue(second.markupModel.allHighlighters.any { it.startOffset == 2 && it.endOffset == 6 })
        } finally {
            if (!first.isDisposed) factory.releaseEditor(first)
            factory.releaseEditor(second)
        }
    }

    fun testApplyRefreshesEditorsAndClearsRemovedPatterns() {
        val factory = EditorFactory.getInstance()
        val editor = factory.createEditor(factory.createDocument("TODO"), project)
        val configurable = HighlightSettingsConfigurable()
        try {
            val panel = configurable.createComponent()
            configurable.reset()
            val table = findTable(panel as Container)!!
            table.setValueAt("#00FF00", 0, 2)
            configurable.apply()
            assertTrue(editor.markupModel.allHighlighters.any { it.textAttributes?.backgroundColor == Color.GREEN })
            HighlightSettingsState.getInstance().patterns.clear()
            configurable.reset()
            configurable.apply()
            assertFalse(editor.markupModel.allHighlighters.any { it.textAttributes?.backgroundColor != null })
        } finally {
            configurable.disposeUIResources()
            factory.releaseEditor(editor)
        }
    }

    fun testApplySavesActiveTableCellEdit() {
        val configurable = HighlightSettingsConfigurable()
        try {
            val panel = configurable.createComponent()
            configurable.reset()
            val table = findTable(panel as Container)!!
            assertTrue(table.editCellAt(0, 0))
            (table.editorComponent as JTextField).text = "FIXME"
            configurable.apply()
            assertEquals("FIXME", HighlightSettingsState.getInstance().patterns.single().pattern)
            assertFalse(table.isEditing)
        } finally {
            configurable.disposeUIResources()
        }
    }

    private fun findTable(container: Container): JTable? {
        for (component in container.components) {
            if (component is JTable) return component
            if (component is Container) findTable(component)?.let { return it }
        }
        return null
    }
}
