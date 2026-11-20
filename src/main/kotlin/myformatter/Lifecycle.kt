package myformatter

import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.editor.Document
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.EditorFactory
import com.intellij.openapi.editor.EditorKind
import com.intellij.openapi.editor.event.DocumentEvent
import com.intellij.openapi.editor.event.DocumentListener
import com.intellij.openapi.editor.event.EditorFactoryEvent
import com.intellij.openapi.editor.event.EditorFactoryListener
import com.intellij.openapi.editor.ex.EditorEx
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.Key
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiFile
import com.intellij.util.Alarm
import com.intellij.util.concurrency.AppExecutorUtil

private const val DEBOUNCE_MS = 150

class EditorFormatter private constructor(private val editor: Editor) : Disposable {
    private val project = checkNotNull(editor.project)
    private val alarm = Alarm(Alarm.ThreadToUse.SWING_THREAD, this)

    /** [plan] is null while the document's PSI is not committed yet and the computation must be retried. */
    private class Result(val stamp: Long, val plan: List<InlayPlan>?)

    init {
        editor.document.addDocumentListener(object : DocumentListener {
            override fun documentChanged(event: DocumentEvent) = schedule()
        }, this)
        schedule()
    }

    private fun schedule() {
        alarm.cancelAllRequests()
        alarm.addRequest(::whenCommitted, DEBOUNCE_MS)
    }

    private fun whenCommitted() {
        PsiDocumentManager.getInstance(project)
            .performLaterWhenAllCommitted(ModalityState.stateForComponent(editor.component), ::compute)
    }

    private fun compute() {
        if (editor.isDisposed) return
        val document = editor.document
        ReadAction.nonBlocking<Result> {
            val psiManager = PsiDocumentManager.getInstance(project)
            val stamp = document.modificationStamp
            val file = psiManager.getPsiFile(document)
            val support = LanguageSupport.forFile(file)
            val diffSupport = if (file == null) diffSupport() else null
            val plan = when {
                support != null -> if (psiManager.isCommitted(document)) planFor(support, file!!, document) else null
                diffSupport != null -> planFor(diffSupport, diffSupport.createDetached(project, document.text), document)
                else -> emptyList()
            }
            Result(stamp, plan)
        }
            .expireWith(this)
            .coalesceBy(this)
            .finishOnUiThread(ModalityState.stateForComponent(editor.component)) { result ->
                if (editor.isDisposed) return@finishOnUiThread
                if (result.plan == null || result.stamp != document.modificationStamp) schedule()
                else InlayApplier.apply(editor, result.plan)
            }
            .submit(AppExecutorUtil.getAppExecutorService())
    }

    private fun planFor(support: LanguageSupport, file: PsiFile, document: Document) =
        calculateInlays(support.collect(file, document))

    /** A diff side without PSI of its own (e.g. a VCS revision) is measured on a throwaway parse of its text. */
    private fun diffSupport(): LanguageSupport? =
        if (editor.editorKind == EditorKind.DIFF) LanguageSupport.forFileType((editor as? EditorEx)?.virtualFile?.fileType) else null

    override fun dispose() {
        if (!editor.isDisposed) {
            val model = editor.inlayModel
            model.execute(true) {
                model.getInlineElementsInRange(0, editor.document.textLength, SpaceRenderer::class.java)
                    .forEach(Disposer::dispose)
            }
        }
    }

    companion object {
        private val KEY = Key.create<EditorFormatter>("myformatter.formatter")

        fun attach(editor: Editor) {
            val project = editor.project ?: return
            if (editor.getUserData(KEY) != null) return
            when (editor.editorKind) {
                EditorKind.MAIN_EDITOR, EditorKind.UNTYPED ->
                    if (LanguageSupport.forFile(PsiDocumentManager.getInstance(project).getPsiFile(editor.document)) == null) return
                // Whether a diff side is supported is only known once the viewer assigns its file, so it is decided per computation.
                EditorKind.DIFF -> {}
                else -> return
            }
            editor.putUserData(KEY, EditorFormatter(editor))
        }

        /** Recomputes every attached editor, e.g. after a setting changed. */
        fun refreshAll() = EditorFactory.getInstance().allEditors.forEach { it.getUserData(KEY)?.schedule() }

        fun detach(editor: Editor) {
            editor.getUserData(KEY)?.let(Disposer::dispose)
            editor.putUserData(KEY, null)
        }
    }
}

class FormatterEditorFactoryListener : EditorFactoryListener {
    override fun editorCreated(event: EditorFactoryEvent) = EditorFormatter.attach(event.editor)

    override fun editorReleased(event: EditorFactoryEvent) = EditorFormatter.detach(event.editor)
}
