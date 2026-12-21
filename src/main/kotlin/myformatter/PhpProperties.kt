package myformatter

import com.intellij.openapi.editor.Document
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiTreeUtil
import com.jetbrains.php.lang.psi.elements.PhpClassFieldsList

/**
 * Class property declarations (`private ?Span $span = null;`), aligned like parameters: the `$name` column and, as an
 * assignment, the `=` of the default value. Class constants are left out.
 */
object PhpPropertyCollector {
    fun collectNames(file: PsiFile, document: Document): List<List<Member>> =
        propertiesPerClass(file).flatMap { properties -> groupDecls(properties.map { nameDecl(it, document) }) }

    fun collectDefaults(file: PsiFile, document: Document): List<List<Member>> =
        propertiesPerClass(file).flatMap { properties -> groupDecls(properties.mapNotNull { defaultDecl(it, document) }) }

    /** Property declarations, in document order, grouped by the class body that holds them. */
    private fun propertiesPerClass(file: PsiFile): Collection<List<PhpClassFieldsList>> =
        PsiTreeUtil.findChildrenOfType(file, PhpClassFieldsList::class.java)
            .filter { list -> list.fields.isNotEmpty() && list.fields.none { it.isConstant } }
            .groupBy { it.parent }
            .values

    /** Starts at the modifiers, so an attribute on the line above does not count as the declaration's first line. */
    private fun declarationStart(list: PhpClassFieldsList): Int =
        (list.modifierList ?: list).textRange.startOffset

    /** A list declaring several properties (`private $a, $b;`) has no single name cell, so it ends the run. */
    private fun nameDecl(list: PhpClassFieldsList, doc: Document): Decl {
        val nameStart = list.fields.singleOrNull()?.nameIdentifier?.textRange?.startOffset
        val start = declarationStart(list)
        val firstLine = doc.getLineNumber(start)
        val nameOffset = nameStart ?: start
        val nameLine = doc.getLineNumber(nameOffset)
        return Decl(
            firstLine = firstLine,
            lastLine = doc.getLineNumber(list.textRange.endOffset),
            alignLine = nameLine,
            alignOffset = nameOffset,
            alignColumn = nameOffset - doc.getLineStartOffset(nameLine),
            named = nameStart != null,
            startsLine = doc.getText(TextRange(doc.getLineStartOffset(firstLine), start)).isBlank(),
            commentGap = trailingCommentGap(list.containingFile, doc, nameLine),
        )
    }

    /** Null for a property without a default value; several properties on one line come out unalignable. */
    private fun defaultDecl(list: PhpClassFieldsList, doc: Document): Decl? {
        val value = list.fields.singleOrNull()?.defaultValue ?: return null
        val op = PsiTreeUtil.skipWhitespacesAndCommentsBackward(value) ?: return null
        if (op.text != "=") return null
        return assignmentDecl(list.containingFile, doc, declarationStart(list), list.textRange.endOffset, op.textRange)
    }
}
