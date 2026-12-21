package myformatter

import com.intellij.openapi.editor.Document
import com.intellij.openapi.fileTypes.FileType
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiFileFactory
import com.jetbrains.php.lang.PhpFileType
import com.jetbrains.php.lang.PhpLanguage
import com.jetbrains.php.lang.psi.PhpFile

class PhpSupport : LanguageSupport {
    override val displayName get() = "PHP"

    override fun isFile(file: PsiFile) = file is PhpFile

    override fun isFileType(fileType: FileType) = fileType == PhpFileType.INSTANCE

    override fun createDetached(project: Project, text: String): PsiFile =
        PsiFileFactory.getInstance(project).createFileFromText("diff.php", PhpLanguage.INSTANCE, text)

    /** Parameters and class properties align the `$name` column, named arguments the value column. */
    override fun collectParameters(file: PsiFile, document: Document) =
        PhpParamCollector.collect(file, document) +
            PhpPropertyCollector.collectNames(file, document) +
            PhpNamedArgumentCollector.collect(file, document)

    /** Assignment statements and the `=` of property defaults. */
    override fun collectAssignments(file: PsiFile, document: Document) =
        PhpAssignmentCollector.collect(file, document) + PhpPropertyCollector.collectDefaults(file, document)
}
