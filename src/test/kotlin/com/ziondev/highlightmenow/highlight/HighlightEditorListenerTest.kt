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
            WriteCommandAction.runWriteCommandAction(project) { document.setText("  nothing  ") }
            val deadline = System.nanoTime() + 10_000_000_000L
            while (second.markupModel.allHighlighters.isNotEmpty() && System.nanoTime() < deadline) {
                com.intellij.util.ui.UIUtil.dispatchAllInvocationEvents()
                Thread.sleep(10)
            }
            assertTrue(second.markupModel.allHighlighters.isEmpty())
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

    fun testCaseSensitivePatternAndDefaultIgnoreCase() {
        val state = HighlightSettingsState.getInstance()
        state.patterns.single().caseSensitive = true
        val factory = EditorFactory.getInstance()
        val editor = factory.createEditor(factory.createDocument("todo TODO"), project)
        try {
            assertFalse(editor.markupModel.allHighlighters.any { it.startOffset == 0 && it.endOffset == 4 })
            assertTrue(editor.markupModel.allHighlighters.any { it.startOffset == 5 && it.endOffset == 9 })
            state.patterns.single().caseSensitive = false
            HighlightEditorListener.refreshOpenEditors()
            assertTrue(editor.markupModel.allHighlighters.any { it.startOffset == 0 && it.endOffset == 4 })
        } finally {
            factory.releaseEditor(editor)
        }
    }

    fun testApplyRejectsInvalidRegexWithoutChangingSavedSettings() {
        val configurable = HighlightSettingsConfigurable()
        try {
            val table = findTable(configurable.createComponent() as Container)!!
            configurable.reset()
            table.setValueAt("[", 0, 0)
            try {
                configurable.apply()
                fail("Invalid regex should prevent applying settings")
            } catch (error: com.intellij.openapi.options.ConfigurationException) {
                assertTrue(error.message!!.contains("row 1"))
            }
            assertEquals("TODO", HighlightSettingsState.getInstance().patterns.single().pattern)
            val component = table.prepareRenderer(table.getCellRenderer(0, 0), 0, 0) as javax.swing.JComponent
            assertNotNull(component.toolTipText)
        } finally {
            configurable.disposeUIResources()
        }
    }

    fun testFullLineModeUsesLineTargetAndDeduplicatesBackground() {
        val state = HighlightSettingsState.getInstance()
        state.highlightEntireLine = true
        val factory = EditorFactory.getInstance()
        val editor = factory.createEditor(factory.createDocument("  TODO TODO  "), project)
        try {
            fun backgrounds() = editor.markupModel.allHighlighters.filter {
                it.layer == com.intellij.openapi.editor.markup.HighlighterLayer.SELECTION - 1
            }
            assertEquals(1, backgrounds().size)
            assertEquals(com.intellij.openapi.editor.markup.HighlighterTargetArea.LINES_IN_RANGE,
                backgrounds().single().targetArea)
            state.highlightEntireLine = false
            HighlightEditorListener.refreshOpenEditors()
            assertEquals(1, backgrounds().size)
            assertEquals(com.intellij.openapi.editor.markup.HighlighterTargetArea.EXACT_RANGE,
                backgrounds().single().targetArea)
            assertEquals(2, backgrounds().single().startOffset)
            assertEquals(11, backgrounds().single().endOffset)
        } finally {
            factory.releaseEditor(editor)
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
