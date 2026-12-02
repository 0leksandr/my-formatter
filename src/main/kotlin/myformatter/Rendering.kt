package myformatter

import com.intellij.openapi.editor.EditorCustomElementRenderer
import com.intellij.openapi.editor.FoldRegion
import com.intellij.openapi.editor.Inlay
import com.intellij.openapi.editor.InlayProperties
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.ex.FoldingModelEx
import com.intellij.openapi.editor.ex.util.EditorUtil
import com.intellij.openapi.editor.impl.EditorImpl
import com.intellij.openapi.editor.markup.TextAttributes
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.Key
import com.intellij.openapi.util.TextRange
import java.awt.Graphics2D
import java.awt.geom.Rectangle2D

/** Exact (fractional) advance of a space; the int-valued EditorUtil variant drifts ~0.4px per cell. */
fun plainSpaceWidth(editor: Editor): Float =
    (editor as? EditorImpl)?.view?.plainSpaceWidth ?: EditorUtil.getPlainSpaceWidth(editor).toFloat()

class SpaceRenderer(val cells: Int) : EditorCustomElementRenderer {
    override fun calcWidthInPixels(inlay: Inlay<*>): Int = Math.round(cells * plainSpaceWidth(inlay.editor))

    override fun paint(inlay: Inlay<*>, g: Graphics2D, targetRegion: Rectangle2D, textAttributes: TextAttributes) {}
}

object InlayApplier {
    /** Marks the fold regions that hide spaces in front of a trailing comment, as opposed to anyone else's. */
    private val HIDDEN = Key.create<Boolean>("myformatter.hidden")

    /** This plugin's fold regions in [editor]. */
    fun hiddenRegions(editor: Editor): List<FoldRegion> = editor.foldingModel.allFoldRegions.filter { it.getUserData(HIDDEN) == true }

    /** Brings this plugin's inlays and fold regions in line with [plan], leaving unchanged ones untouched. */
    fun apply(editor: Editor, plan: List<InlayPlan>) {
        val model = editor.inlayModel
        val wanted = plan.associateBy { it.offset }
        val kept = HashSet<Int>()
        model.execute(true) {
            for (inlay in model.getInlineElementsInRange(0, editor.document.textLength, SpaceRenderer::class.java)) {
                val p = wanted[inlay.offset]
                if (p != null && p.extraCells == inlay.renderer.cells && kept.add(inlay.offset)) continue
                Disposer.dispose(inlay)
            }
            for (p in plan) {
                if (p.offset in kept) continue
                model.addInlineElement(p.offset, InlayProperties().relatesToPrecedingText(true), SpaceRenderer(p.extraCells))
            }
        }
        applyHidden(editor, plan.mapNotNullTo(HashSet()) { it.hidden })
    }

    /** Removes every inlay and fold region of this plugin. */
    fun clear(editor: Editor) = apply(editor, emptyList())

    private fun applyHidden(editor: Editor, wanted: Set<TextRange>) {
        val existing = hiddenRegions(editor)
        val obsolete = existing.filter { !it.isValid || it.isExpanded || it.textRange !in wanted }
        val missing = wanted - existing.filter { it !in obsolete }.mapTo(HashSet()) { it.textRange }
        if (obsolete.isEmpty() && missing.isEmpty()) return
        val folding = editor.foldingModel
        folding.runBatchFoldingOperation {
            obsolete.forEach(folding::removeFoldRegion)
            for (range in missing) {
                // Never expands: the user cannot unfold it, and it shows nothing in its place.
                val region = (folding as? FoldingModelEx)?.createFoldRegion(range.startOffset, range.endOffset, "", null, true)
                    ?: folding.addFoldRegion(range.startOffset, range.endOffset, "")
                    ?: continue
                region.putUserData(HIDDEN, true)
                region.isExpanded = false
            }
        }
    }
}
