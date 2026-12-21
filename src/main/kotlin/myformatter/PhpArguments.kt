package myformatter

import com.intellij.openapi.editor.Document
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.util.PsiTreeUtil
import com.jetbrains.php.lang.lexer.PhpTokenTypes
import com.jetbrains.php.lang.psi.elements.ParameterList

/**
 * Aligns the value column of named arguments (`endpoint: $url,`), like gofmt aligns the values of `key: value` lines. A
 * named argument has no PSI element of its own: it is an identifier, a colon and the value, among the argument list's
 * children, so the list is split at its commas. A positional argument ends the run.
 */
object PhpNamedArgumentCollector {
    fun collect(file: PsiFile, document: Document): List<List<Member>> =
        PsiTreeUtil.findChildrenOfType(file, ParameterList::class.java).flatMap { list ->
            val arguments = argumentsOf(list)
            if (arguments.none(::isNamed)) emptyList() else groupDecls(arguments.map { toDecl(it, document) })
        }

    /** The code elements of each argument of [list], without whitespace, comments and the commas between them. */
    private fun argumentsOf(list: ParameterList): List<List<PsiElement>> {
        val arguments = mutableListOf(mutableListOf<PsiElement>())
        for (child in generateSequence(list.firstChild) { it.nextSibling }) {
            when {
                child is PsiWhiteSpace || child is PsiComment -> {}
                child.node.elementType == PhpTokenTypes.opCOMMA -> arguments += mutableListOf<PsiElement>()
                else -> arguments.last() += child
            }
        }
        return arguments.filter { it.isNotEmpty() }
    }

    private fun isNamed(argument: List<PsiElement>): Boolean =
        argument.size >= 3 &&
            argument[0].node.elementType == PhpTokenTypes.IDENTIFIER &&
            argument[1].node.elementType == PhpTokenTypes.opCOLON

    private fun toDecl(argument: List<PsiElement>, doc: Document): Decl {
        val start = argument.first().textRange.startOffset
        val end = argument.last().textRange.endOffset
        val firstLine = doc.getLineNumber(start)
        val valueStart = if (isNamed(argument)) argument[2].textRange.startOffset else start
        val valueLine = doc.getLineNumber(valueStart)
        return Decl(
            firstLine = firstLine,
            lastLine = doc.getLineNumber(end),
            alignLine = valueLine,
            alignOffset = valueStart,
            alignColumn = valueStart - doc.getLineStartOffset(valueLine),
            named = isNamed(argument),
            startsLine = doc.getText(TextRange(doc.getLineStartOffset(firstLine), start)).isBlank(),
            commentGap = trailingCommentGap(argument.first().containingFile, doc, valueLine),
        )
    }
}
