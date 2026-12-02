package myformatter

import com.intellij.notification.NotificationType
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.EditorFactory
import com.intellij.psi.PsiDocumentManager
import com.intellij.sh.ShFileType
import com.intellij.testFramework.fixtures.BasePlatformTestCase

/** Shell scripts, through the bundled Shell Script plugin; runs in the GoLand sandbox with the Go tests. */
class ShFormatterPlatformTest : BasePlatformTestCase() {
    /** Source text with every inlay rendered as that many spaces. */
    private fun display(editor: Editor = myFixture.editor): String {
        val inlays = editor.inlayModel
            .getInlineElementsInRange(0, editor.document.textLength, SpaceRenderer::class.java)
            .sortedBy { it.offset }
        val text = editor.document.text
        val out = StringBuilder()
        var prev = 0
        for (inlay in inlays) {
            out.append(text, prev, inlay.offset).append(" ".repeat(inlay.renderer.cells))
            prev = inlay.offset
        }
        return out.append(text, prev, text.length).toString()
    }

    private fun assertAligned(source: String, expected: String) {
        myFixture.configureByText("a.sh", source.trimIndent())
        val doc = myFixture.editor.document
        val file = PsiDocumentManager.getInstance(project).getPsiFile(doc)!!
        InlayApplier.apply(myFixture.editor, calculateInlays(ShSupport().collect(file, doc)))
        assertEquals(expected.trimIndent(), display())
    }

    fun testRegisteredThroughTheExtensionPoint() {
        assertTrue(LanguageSupport.forFileType(ShFileType.INSTANCE) is ShSupport)
        assertTrue(LanguageSupport.forFile(myFixture.configureByText("a.sh", "a=1\n")) is ShSupport)
    }

    fun testBubbleListsTheLanguagesOrWarnsWhenThereIsNone() {
        val (none, noneType) = SupportedLanguagesActivity.message(emptyList())
        assertEquals(NotificationType.WARNING, noneType)
        assertTrue(none, none.startsWith("My Formatter does nothing in this IDE."))
        assertEquals(
            "The My Formatter plugin in this IDE will work on: Shell" to NotificationType.INFORMATION,
            SupportedLanguagesActivity.message(listOf(ShSupport())),
        )
        // The GoLand sandbox registers Go and Shell, in whatever order they load.
        assertEquals(
            "The My Formatter plugin in this IDE will work on: Go, Shell" to NotificationType.INFORMATION,
            SupportedLanguagesActivity.message(LanguageSupport.EP_NAME.extensionList),
        )
    }

    fun testTopLevelAssignmentsRightAlignOperators() = assertAligned(
        """
        a=1
        bbb=2
        cc+=3
        arr=(1 2)
        """,
        """
        a  =1
        bbb=2
        cc+=3
        arr=(1 2)
        """,
    )

    fun testDeclarationCommandsInAFunctionBody() = assertAligned(
        """
        f() {
          local x=1
          yy=2

          export zzz=3
          declare -r w=4
        }
        """,
        """
        f() {
          local x=1
          yy     =2

          export zzz  =3
          declare -r w=4
        }
        """,
    )

    fun testCommandsThatOnlyContainAssignmentsEndTheGroup() = assertAligned(
        """
        a=1
        A=1 cmd
        bbb=2
        local x=1 y=2
        cc=3
        local x=1 y
        d=4
        ee=5
        """,
        """
        a=1
        A=1 cmd
        bbb=2
        local x=1 y=2
        cc=3
        local x=1 y
        d =4
        ee=5
        """,
    )

    fun testSeveralAssignmentsOnOneLineEndTheGroup() = assertAligned(
        """
        a=1
        b=2; c=3
        dd=4
        e=5
        """,
        """
        a=1
        b=2; c=3
        dd=4
        e =5
        """,
    )

    fun testDetachedParseForDiffSides() {
        val text = "a=1\nbbb=2\n"
        val file = ShSupport().createDetached(project, text)
        val doc = EditorFactory.getInstance().createDocument(text)
        val padded = calculateInlays(ShSupport().collect(file, doc)).map { it.offset to it.extraCells }
        assertEquals(listOf(1 to 2), padded)
    }
}
