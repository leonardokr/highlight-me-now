package com.ziondev.highlightmenow.highlight

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.editor.EditorFactory
import com.intellij.openapi.util.Disposer
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.ui.UIUtil
import com.ziondev.highlightmenow.settings.*
import java.awt.Color

class HighlightEngineTest : BasePlatformTestCase() {
    private val todo = PatternDefinition("TODO", "#000000", "#FFFF00", false)
    private fun config(vararg patterns: PatternDefinition, entireLine: Boolean = true) =
        HighlightConfiguration(patterns.toList(), entireLine)

    fun testEmptyInvalidAndColorlessPatterns() {
        val finder = HighlightMatchFinder()
        assertTrue(finder.find("", config(todo)).isEmpty())
        assertTrue(finder.find("TODO", config(todo.copy(pattern = "["))).isEmpty())
        assertTrue(finder.find("TODO", config(todo.copy(pattern = ""))).isEmpty())
        assertTrue(finder.find("TODO", config(todo.copy(color = "", background = ""))).isEmpty())
        assertTrue(finder.find("nothing", config(todo)).isEmpty())
    }

    fun testLineModesDeduplicationAndOverlappingPatterns() {
        val finder = HighlightMatchFinder()
        val text = "  TODO TODO  \nother"
        val full = finder.find(text, config(todo, todo.copy(pattern = "DO", background = "#00FF00")))
        val backgrounds = full.filter { it.lineBackground }
        assertEquals(1, backgrounds.size)
        assertEquals(0, backgrounds.single().start)
        assertEquals(13, backgrounds.single().end)
        assertEquals(Color.YELLOW, backgrounds.single().background)
        assertTrue(backgrounds.single().entireLine)
        assertEquals(4, full.count { !it.lineBackground })
        val content = finder.find(text, config(todo, entireLine = false)).single { it.lineBackground }
        assertEquals(2, content.start)
        assertEquals(11, content.end)
        assertFalse(content.entireLine)
    }

    fun testForegroundOnlyAndCaseSensitiveCacheInvalidation() {
        val finder = HighlightMatchFinder()
        val pattern = todo.copy(background = "", caseSensitive = true)
        val sensitive = finder.find("todo TODO", config(pattern))
        assertEquals(1, sensitive.size)
        assertEquals(5, sensitive.single().start)
        assertEquals(Color.BLACK, sensitive.single().foreground)
        val insensitive = finder.find("todo TODO", config(pattern.copy(caseSensitive = false)))
        assertEquals(2, insensitive.size)
    }

    fun testSettingsSnapshotCannotMutatePersistedBeans() {
        val state = HighlightSettingsState()
        val snapshot = state.snapshot()
        state.patterns[0].pattern = "CHANGED"
        state.patterns[0].caseSensitive = true
        assertEquals("FIX", snapshot.patterns[0].pattern)
        assertFalse(snapshot.patterns[0].caseSensitive)
        try {
            (snapshot.patterns as MutableList).clear()
            fail("Snapshot collection must be immutable")
        } catch (_: UnsupportedOperationException) { }
    }

    fun testCaseSensitivityPersistenceAndLegacyDefault() {
        val stored = HighlightPattern("TODO", "", "", true)
        val restored = com.intellij.util.xmlb.XmlSerializer.deserialize(com.intellij.util.xmlb.XmlSerializer.serialize(stored), HighlightPattern::class.java)
        assertTrue(restored.caseSensitive)
        val legacy = com.intellij.util.xmlb.XmlSerializer.deserialize(org.jdom.Element("HighlightPattern"), HighlightPattern::class.java)
        assertFalse(legacy.caseSensitive)
    }

    fun testDebounceRendersOnlyLatestDocumentAndSettingsRefreshWins() {
        val factory = EditorFactory.getInstance()
        val document = factory.createDocument("TODO")
        val editor = factory.createEditor(document, project)
        var settings = config(todo)
        val rendered = mutableListOf<List<HighlightSpan>>()
        val session = EditorHighlightSession(editor, HighlightSettingsProvider { settings }, HighlightMatchFinder(),
            HighlightRenderer { _, spans ->
                assertTrue(ApplicationManager.getApplication().isDispatchThread)
                rendered.add(spans)
            })
        try {
            session.refreshImmediately()
            WriteCommandAction.runWriteCommandAction(project) { document.setText("TODO FIRST") }
            session.schedule()
            WriteCommandAction.runWriteCommandAction(project) { document.setText("nothing") }
            session.schedule()
            assertEquals("Typing must not rescan synchronously", 1, rendered.size)
            await { rendered.size == 2 }
            assertTrue(rendered.last().isEmpty())
            session.schedule()
            settings = config(todo.copy(pattern = "nothing", background = "#00FF00"))
            session.refreshImmediately()
            assertEquals(Color.GREEN, rendered.last().first().background)
            pumpFor(EditorHighlightSession.DEBOUNCE_MS + 150L)
            assertEquals("Obsolete work must not overwrite Apply", 3, rendered.size)
        } finally {
            Disposer.dispose(session)
            factory.releaseEditor(editor)
        }
    }

    fun testClosingSessionCancelsPendingScan() {
        val factory = EditorFactory.getInstance()
        val editor = factory.createEditor(factory.createDocument("TODO"), project)
        var calls = 0
        val session = EditorHighlightSession(editor, HighlightSettingsProvider { config(todo) }, HighlightMatchFinder(),
            HighlightRenderer { _, _ -> calls++ })
        try {
            session.schedule()
            Disposer.dispose(session)
            pumpFor(EditorHighlightSession.DEBOUNCE_MS + 150L)
            assertEquals(0, calls)
        } finally {
            if (!Disposer.isDisposed(session)) Disposer.dispose(session)
            factory.releaseEditor(editor)
        }
    }

    private fun await(condition: () -> Boolean) {
        val deadline = System.nanoTime() + 10_000_000_000L
        while (!condition() && System.nanoTime() < deadline) {
            UIUtil.dispatchAllInvocationEvents()
            Thread.sleep(10)
        }
        assertTrue("Background highlighting timed out", condition())
    }

    private fun pumpFor(durationMs: Long) {
        val deadline = System.nanoTime() + durationMs * 1_000_000L
        while (System.nanoTime() < deadline) {
            UIUtil.dispatchAllInvocationEvents()
            Thread.sleep(10)
        }
    }
}
