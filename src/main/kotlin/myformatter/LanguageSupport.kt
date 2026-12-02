package myformatter

import com.intellij.openapi.editor.Document
import com.intellij.openapi.extensions.ExtensionPointName
import com.intellij.openapi.fileTypes.FileType
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiFile

/** Everything the formatter needs to know about one language; registered by that language's optional plugin config. */
interface LanguageSupport {
    /** The language's name as shown to the user, e.g. in [SupportedLanguagesActivity]'s bubble. */
    val displayName: String

    fun isFile(file: PsiFile): Boolean

    fun isFileType(fileType: FileType): Boolean

    /** Parses [text] as a throwaway file, for diff sides that have no PSI of their own. */
    fun createDetached(project: Project, text: String): PsiFile

    /** Alignment groups of function parameters. */
    fun collectParameters(file: PsiFile, document: Document): List<List<Member>>

    /** Alignment groups of the operators of consecutive assignment statements. */
    fun collectAssignments(file: PsiFile, document: Document): List<List<Member>>

    /** The groups of every feature that is enabled in [FormatterSettings]. */
    fun collect(file: PsiFile, document: Document): List<List<Member>> {
        val settings = FormatterSettings.getInstance()
        return (if (settings.alignParameters) collectParameters(file, document) else emptyList()) +
            (if (settings.alignAssignments) collectAssignments(file, document) else emptyList())
    }

    companion object {
        val EP_NAME = ExtensionPointName.create<LanguageSupport>("com.nezhraba.myformatter.languageSupport")

        fun forFile(file: PsiFile?): LanguageSupport? = file?.let { f -> EP_NAME.extensionList.firstOrNull { it.isFile(f) } }

        fun forFileType(fileType: FileType?): LanguageSupport? =
            fileType?.let { t -> EP_NAME.extensionList.firstOrNull { it.isFileType(t) } }
    }
}
