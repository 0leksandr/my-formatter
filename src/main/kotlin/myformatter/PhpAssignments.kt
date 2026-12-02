package myformatter

import com.intellij.openapi.editor.Document
import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiTreeUtil
import com.jetbrains.php.lang.psi.elements.AssignmentExpression
import com.jetbrains.php.lang.psi.elements.PhpPsiElement
import com.jetbrains.php.lang.psi.elements.SelfAssignmentExpression
import com.jetbrains.php.lang.psi.elements.Statement

/** Aligns the operator (`=`, `.=`, `??=`, ...) of consecutive single-line assignment statements. */
object PhpAssignmentCollector {
    fun collect(file: PsiFile, document: Document): List<List<Member>> =
        PsiTreeUtil.findChildrenOfType(file, Statement::class.java)
            .mapNotNull { st ->
                val expr = st.firstChild as? PhpPsiElement
                if (expr !is AssignmentExpression && expr !is SelfAssignmentExpression) return@mapNotNull null
                val op = PsiTreeUtil.skipWhitespacesForward(expr.firstChild) ?: return@mapNotNull null
                st to assignmentDecl(file, document,st.textRange.startOffset, st.textRange.endOffset, op.textRange)
            }
            .groupBy { (st, _) -> st.parent }
            .values
            .flatMap { siblings -> groupDecls(siblings.map { it.second }) }
}
