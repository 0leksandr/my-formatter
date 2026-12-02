package myformatter

import com.intellij.openapi.editor.Document
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiTreeUtil
import com.jetbrains.php.lang.psi.elements.Function
import com.jetbrains.php.lang.psi.elements.Parameter

/** Aligns the `$name` column: in PHP the type (and any modifiers) come first, so the name is the cell after them. */
object PhpParamCollector {
    fun collect(file: PsiFile, document: Document): List<List<Member>> =
        PsiTreeUtil.findChildrenOfType(file, Function::class.java).flatMap { fn ->
            groupDecls(fn.parameters.map { toDecl(it, document) })
        }

    private fun toDecl(p: Parameter, doc: Document): Decl {
        val nameStart = p.nameIdentifier?.textRange?.startOffset
        val start = p.textRange.startOffset
        val firstLine = doc.getLineNumber(start)
        val nameOffset = nameStart ?: start
        val nameLine = doc.getLineNumber(nameOffset)
        return Decl(
            firstLine = firstLine,
            lastLine = doc.getLineNumber(p.textRange.endOffset),
            alignLine = nameLine,
            alignOffset = nameOffset,
            alignColumn = nameOffset - doc.getLineStartOffset(nameLine),
            named = nameStart != null,
            startsLine = doc.getText(TextRange(doc.getLineStartOffset(firstLine), start)).isBlank(),
            commentGap = trailingCommentGap(p.containingFile, doc, nameLine),
        )
    }
}
