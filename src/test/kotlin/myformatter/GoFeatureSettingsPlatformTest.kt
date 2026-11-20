package myformatter

import com.intellij.psi.PsiDocumentManager
import com.intellij.testFramework.fixtures.BasePlatformTestCase

/** Each alignment can be switched off without affecting the other. */
class GoFeatureSettingsPlatformTest : BasePlatformTestCase() {
    override fun tearDown() {
        try {
            FormatterSettings.getInstance().alignParameters = true
            FormatterSettings.getInstance().alignAssignments = true
        } finally {
            super.tearDown()
        }
    }

    /** The source characters in front of which the computed inlays sit. */
    private fun paddedAt(): List<Char> {
        myFixture.configureByText(
            "a.go",
            "package p\n\nfunc f(\n\ta int,\n\tbbb string,\n) {\n\tx := 1\n\tyyy = 2\n}\n",
        )
        val doc = myFixture.editor.document
        val file = PsiDocumentManager.getInstance(project).getPsiFile(doc)!!
        return calculateInlays(GoSupport().collect(file, doc)).map { doc.text[it.offset] }.sorted()
    }

    fun testBothAreOnByDefault() = assertEquals(listOf(':', 'i'), paddedAt())

    fun testParametersOff() {
        FormatterSettings.getInstance().alignParameters = false
        assertEquals(listOf(':'), paddedAt())
    }

    fun testAssignmentsOff() {
        FormatterSettings.getInstance().alignAssignments = false
        assertEquals(listOf('i'), paddedAt())
    }

    fun testBothOff() {
        FormatterSettings.getInstance().alignParameters = false
        FormatterSettings.getInstance().alignAssignments = false
        assertEquals(emptyList<Char>(), paddedAt())
    }
}
