package myformatter

import com.goide.psi.GoFunctionLit
import com.goide.psi.GoFunctionOrMethodDeclaration
import com.goide.psi.GoMethodSpec
import com.goide.psi.GoParameterDeclaration
import com.intellij.openapi.editor.Document
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiTreeUtil

object GoParamCollector {
    fun collect(file: PsiFile, document: Document): List<List<Member>> =
        (PsiTreeUtil.findChildrenOfType(file, GoFunctionOrMethodDeclaration::class.java) +
            PsiTreeUtil.findChildrenOfType(file, GoFunctionLit::class.java) +
            PsiTreeUtil.findChildrenOfType(file, GoMethodSpec::class.java)).flatMap { fn ->
            val params = fn.signature?.parameters ?: return@flatMap emptyList()
            groupDecls(params.parameterDeclarationList.map { toDecl(it, document) })
        }

    private fun toDecl(d: GoParameterDeclaration, doc: Document): Decl {
        val typeStart = (d.tripleDot ?: d.type)?.textRange?.startOffset
        val firstName = d.paramDefinitionList.firstOrNull()?.textRange?.startOffset
        val start = firstName ?: d.textRange.startOffset
        val firstLine = doc.getLineNumber(start)
        val lineStart = doc.getLineStartOffset(firstLine)
        val alignLine = if (typeStart != null) doc.getLineNumber(typeStart) else firstLine
        val alignColumn = if (typeStart != null) typeStart - doc.getLineStartOffset(alignLine) else 0
        return Decl(
            firstLine = firstLine,
            lastLine = doc.getLineNumber(d.textRange.endOffset),
            alignLine = alignLine,
            alignOffset = typeStart ?: start,
            alignColumn = alignColumn,
            named = firstName != null && typeStart != null,
            startsLine = doc.getText(TextRange(lineStart, start)).isBlank(),
            commentGap = trailingCommentGap(d.containingFile, doc, alignLine),
        )
    }
}
