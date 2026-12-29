package com.ziondev.highlightmenow.highlight

import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.EditorFactory
import com.intellij.openapi.editor.event.DocumentEvent
import com.intellij.openapi.editor.event.DocumentListener
import com.intellij.openapi.editor.event.EditorFactoryEvent
import com.intellij.openapi.editor.event.EditorFactoryListener
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.Key
import com.intellij.util.Alarm
import com.intellij.util.concurrency.AppExecutorUtil
import com.ziondev.highlightmenow.settings.ApplicationHighlightSettingsProvider
import com.ziondev.highlightmenow.settings.HighlightSettingsProvider
import org.jetbrains.concurrency.CancellablePromise

class HighlightEditorListener(
    private val settings: HighlightSettingsProvider = ApplicationHighlightSettingsProvider,
    private val finder: HighlightMatchFinder = HighlightMatchFinder(),
    private val renderer: HighlightRenderer = MarkupHighlightRenderer()
) : EditorFactoryListener {
    override fun editorCreated(event: EditorFactoryEvent) {
        val editor = event.editor
        val session = EditorHighlightSession(editor, settings, finder, renderer)
        editor.putUserData(SESSION_KEY, session)
        editor.document.addDocumentListener(object : DocumentListener {
            override fun documentChanged(event: DocumentEvent) = session.schedule()
        }, session)
        session.refreshImmediately()
    }

    override fun editorReleased(event: EditorFactoryEvent) {
        event.editor.getUserData(SESSION_KEY)?.let(Disposer::dispose)
        event.editor.putUserData(SESSION_KEY, null)
    }

    companion object {
        private val SESSION_KEY = Key.create<EditorHighlightSession>("HighlightMeNow.session")
        fun refreshOpenEditors() {
            EditorFactory.getInstance().allEditors.filterNot { it.isDisposed }.forEach {
                it.getUserData(SESSION_KEY)?.refreshImmediately()
            }
        }
    }
}

internal class EditorHighlightSession(
    private val editor: Editor,
    private val settings: HighlightSettingsProvider,
    private val finder: HighlightMatchFinder,
    private val renderer: HighlightRenderer
) : Disposable {
    private val alarm = Alarm(Alarm.ThreadToUse.SWING_THREAD, this)
    private var pending: CancellablePromise<List<HighlightSpan>>? = null
    private var generation = 0L
    @Volatile private var disposed = false

    private fun cancelPending() {
        generation++
        alarm.cancelAllRequests()
        pending?.cancel()
        pending = null
    }

    fun refreshImmediately() {
        if (disposed || editor.isDisposed) return
        cancelPending()
        renderer.render(editor, finder.find(editor.document.immutableCharSequence, settings.snapshot()))
    }

    fun schedule() {
        if (disposed || editor.isDisposed) return
        cancelPending()
        val request = generation
        val configuration = settings.snapshot()
        val document = editor.document
        val stamp = document.modificationStamp
        val text = document.immutableCharSequence
        alarm.addRequest({
            if (!disposed && !editor.isDisposed) {
                pending = ReadAction.nonBlocking<List<HighlightSpan>> { finder.find(text, configuration) }
                    .expireWith(this)
                    .finishOnUiThread(ModalityState.any()) { highlights ->
                        if (!disposed && !editor.isDisposed && request == generation &&
                            stamp == document.modificationStamp && configuration == settings.snapshot()) {
                            renderer.render(editor, highlights)
                        }
                    }
                    .submit(AppExecutorUtil.getAppExecutorService())
            }
        }, DEBOUNCE_MS)
    }

    override fun dispose() {
        disposed = true
        pending?.cancel()
        pending = null
    }

    companion object {
        const val DEBOUNCE_MS = 250
    }
}
