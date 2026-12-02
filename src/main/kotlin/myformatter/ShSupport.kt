package myformatter

import com.intellij.openapi.editor.Document
import com.intellij.openapi.fileTypes.FileType
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiFileFactory
import com.intellij.sh.ShFileType
import com.intellij.sh.ShLanguage
import com.intellij.sh.psi.ShFile

/** Shell scripts: assignments only, since shell functions declare no parameters. */
class ShSupport : LanguageSupport {
    override val displayName get() = "Shell"

    override fun isFile(file: PsiFile) = file is ShFile

    override fun isFileType(fileType: FileType) = fileType == ShFileType.INSTANCE

    override fun createDetached(project: Project, text: String): PsiFile =
        PsiFileFactory.getInstance(project).createFileFromText("diff.sh", ShLanguage.INSTANCE, text)

    override fun collectParameters(file: PsiFile, document: Document) = emptyList<List<Member>>()

    override fun collectAssignments(file: PsiFile, document: Document) = ShAssignmentCollector.collect(file, document)
}
