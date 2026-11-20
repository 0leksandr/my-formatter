package myformatter

import com.intellij.openapi.editor.EditorCustomElementRenderer
import com.intellij.openapi.editor.Inlay
import com.intellij.openapi.editor.InlayProperties
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.ex.util.EditorUtil
import com.intellij.openapi.editor.impl.EditorImpl
import com.intellij.openapi.editor.markup.TextAttributes
import com.intellij.openapi.util.Disposer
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
    /** Brings this plugin's inlays in line with [plan], leaving unchanged ones untouched. */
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
    }
}
