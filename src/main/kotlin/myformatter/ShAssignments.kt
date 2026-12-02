package myformatter

import com.intellij.openapi.editor.Document
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.sh.ShTypes
import com.intellij.sh.psi.ShAssignmentCommand
import com.intellij.sh.psi.ShCommandsList
import com.intellij.sh.psi.ShGenericCommandDirective
import com.intellij.sh.psi.ShSimpleCommand
import com.intellij.sh.psi.ShSimpleCommandElement

/** Aligns the operator (`=`, `+=`) of consecutive single-line shell assignments, also behind `local`, `export`, .... */
object ShAssignmentCollector {
    private val DECLARERS = setOf("local", "export", "readonly", "declare", "typeset")

    fun collect(file: PsiFile, document: Document): List<List<Member>> =
        PsiTreeUtil.findChildrenOfType(file, ShAssignmentCommand::class.java)
            .mapNotNull { a ->
                val st = statementOf(a) ?: return@mapNotNull null
                val op = a.plusAssign ?: a.node.findChildByType(ShTypes.ASSIGN)?.psi ?: return@mapNotNull null
                st to assignmentDecl(file, document,st.textRange.startOffset, st.textRange.endOffset, op.textRange)
            }
            .groupBy { (st, _) -> st.parent }
            .values
            .flatMap { siblings -> groupDecls(siblings.map { it.second }) }

    /**
     * The statement [a] stands for: the assignment itself, or the `local`/`export`/... command holding it as its only
     * and last argument. Null when it is only part of a command: `A=1 cmd`, `local a=1 b=2`.
     */
    private fun statementOf(a: ShAssignmentCommand): PsiElement? {
        var st: PsiElement = a
        when (val parent = a.parent) {
            is ShSimpleCommand -> return null
            is ShSimpleCommandElement -> {
                val cmd = parent.parent as? ShSimpleCommand ?: return null
                val directive = cmd.firstChild as? ShGenericCommandDirective ?: return null
                if (directive.text !in DECLARERS) return null
                // Flags such as `-r` are simple command elements too, so count only the assignments.
                val assignments = PsiTreeUtil.getChildrenOfTypeAsList(cmd, ShSimpleCommandElement::class.java)
                    .count { it.firstChild is ShAssignmentCommand }
                if (assignments != 1) return null
                val last = generateSequence(cmd.lastChild) { it.prevSibling }.firstOrNull { it !is PsiWhiteSpace }
                if (last != parent) return null
                st = cmd
            }
        }
        // At top level each statement sits alone in its own commands list; step out so that consecutive ones share a parent.
        val list = st.parent
        if (list is ShCommandsList && list.commandList.singleOrNull() == st) st = list
        return st
    }
}
