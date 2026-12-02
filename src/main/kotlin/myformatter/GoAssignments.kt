package myformatter

import com.goide.psi.GoAssignmentStatement
import com.goide.psi.GoShortVarDeclaration
import com.goide.psi.GoSimpleStatement
import com.intellij.openapi.editor.Document
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiTreeUtil

/** Aligns the operator (`=`, `:=`, `+=`, ...) of consecutive single-line assignments, e.g. `a.b = 1` over `a.bcd := 2`. */
object GoAssignmentCollector {
    private class Assignment(val statement: PsiElement, val op: PsiElement)

    fun collect(file: PsiFile, document: Document): List<List<Member>> {
        val assignments = PsiTreeUtil.findChildrenOfType(file, GoAssignmentStatement::class.java)
            .map { s -> Assignment(s, s.assignOp) } +
            PsiTreeUtil.findChildrenOfType(file, GoShortVarDeclaration::class.java)
                .map { d -> Assignment(d.parent as? GoSimpleStatement ?: d, d.varAssign) }
        return assignments
            .sortedBy { it.statement.textRange.startOffset }
            .groupBy { it.statement.parent }
            .values
            .flatMap { siblings -> groupDecls(siblings.map { toDecl(it, document) }) }
    }

    private fun toDecl(a: Assignment, doc: Document): Decl {
        val range = a.statement.textRange
        return assignmentDecl(a.statement.containingFile, doc, range.startOffset, range.endOffset, a.op.textRange)
    }
}
