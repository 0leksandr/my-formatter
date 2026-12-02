package myformatter

import com.intellij.openapi.editor.Editor

/** What [editor] shows: its text with every inlay rendered as that many spaces and the hidden spaces left out. */
fun renderedText(editor: Editor): String {
    val text = editor.document.text
    val inlays = editor.inlayModel
        .getInlineElementsInRange(0, text.length, SpaceRenderer::class.java)
        .map { it.offset to " ".repeat(it.renderer.cells) }
    val hidden = InlayApplier.hiddenRegions(editor).filter { !it.isExpanded }.map { it.startOffset to it.endOffset }
    val out = StringBuilder()
    for (i in 0..text.length) {
        inlays.filter { it.first == i }.forEach { out.append(it.second) }
        if (i < text.length && hidden.none { (start, end) -> i in start until end }) out.append(text[i])
    }
    return out.toString()
}
