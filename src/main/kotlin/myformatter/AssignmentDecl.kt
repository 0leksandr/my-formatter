package myformatter

import com.intellij.openapi.editor.Document
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiFile

/**
 * An assignment statement spanning [start]..[end] as a [Decl]. Operators are right-aligned (`:=` over ` =`), so the
 * aligned column is where [op] ends, while the padding goes in front of it.
 */
fun assignmentDecl(file: PsiFile, doc: Document, start: Int, end: Int, op: TextRange): Decl {
    val firstLine = doc.getLineNumber(start)
    val opLine = doc.getLineNumber(op.startOffset)
    return Decl(
        firstLine = firstLine,
        lastLine = doc.getLineNumber(end),
        alignLine = opLine,
        alignOffset = op.startOffset,
        alignColumn = op.endOffset - doc.getLineStartOffset(opLine),
        named = true,
        startsLine = doc.getText(TextRange(doc.getLineStartOffset(firstLine), start)).isBlank(),
        commentGap = trailingCommentGap(file, doc, opLine),
    )
}
