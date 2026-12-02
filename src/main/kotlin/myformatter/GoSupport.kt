package myformatter

import com.goide.GoFileType
import com.goide.GoLanguage
import com.goide.psi.GoFile
import com.intellij.openapi.editor.Document
import com.intellij.openapi.fileTypes.FileType
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiFileFactory

class GoSupport : LanguageSupport {
    override val displayName get() = "Go"

    override fun isFile(file: PsiFile) = file is GoFile

    override fun isFileType(fileType: FileType) = fileType == GoFileType.INSTANCE

    override fun createDetached(project: Project, text: String): PsiFile =
        PsiFileFactory.getInstance(project).createFileFromText("diff.go", GoLanguage.INSTANCE, text)

    override fun collectParameters(file: PsiFile, document: Document) = GoParamCollector.collect(file, document)

    override fun collectAssignments(file: PsiFile, document: Document) = GoAssignmentCollector.collect(file, document)
}
