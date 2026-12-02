package myformatter

import com.goide.GoFileType
import com.intellij.codeInsight.folding.CodeFoldingManager
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.command.undo.UndoManager
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.FoldRegion
import com.intellij.openapi.editor.EditorFactory
import com.intellij.openapi.editor.EditorKind
import com.intellij.openapi.editor.ex.EditorEx
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.fileEditor.TextEditor
import com.intellij.psi.PsiDocumentManager
import com.intellij.openapi.fileTypes.FileType
import com.intellij.openapi.fileTypes.PlainTextFileType
import com.intellij.testFramework.LightVirtualFile
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase

class GoFormatterPlatformTest : BasePlatformTestCase() {
    private fun tabs(s: String) = s.trimIndent().lines().joinToString("\n") { line ->
        val spaces = line.length - line.trimStart(' ').length
        "\t".repeat(spaces / 4) + line.substring(spaces / 4 * 4)
    }

    private fun display(editor: Editor = myFixture.editor) = renderedText(editor)

    /** Runs collection + calculation + rendering synchronously, without the debounced lifecycle. */
    private fun align(source: String): String {
        myFixture.configureByText("a.go", tabs(source))
        val doc = myFixture.editor.document
        val file = PsiDocumentManager.getInstance(project).getPsiFile(doc)!!
        InlayApplier.apply(myFixture.editor, calculateInlays(GoSupport().collect(file, doc)))
        return display()
    }

    private fun assertAligned(source: String, expected: String) = assertEquals(tabs(expected), align(source))

    fun testRegisteredThroughTheExtensionPoint() {
        myFixture.configureByText("a.go", "package p\n")
        assertTrue(LanguageSupport.forFile(myFixture.file) is GoSupport)
    }

    fun testConsecutiveAssignments() = assertAligned(
        """
        package p

        func f() asyncapi.Message {
            var msg asyncapi.Message
            msg.Payload.EventId = "event-1"
            msg.Payload.OccurredAt = time.Date(2026, 5, 18, 0, 59, 30, 0, time.UTC)
            msg.Payload.Payload.UserExternalId = userID
            msg.Payload.Payload.Amount = amount

            msg.A = 1
            msg.Long = 2
            return msg
        }
        """,
        """
        package p

        func f() asyncapi.Message {
            var msg asyncapi.Message
            msg.Payload.EventId                = "event-1"
            msg.Payload.OccurredAt             = time.Date(2026, 5, 18, 0, 59, 30, 0, time.UTC)
            msg.Payload.Payload.UserExternalId = userID
            msg.Payload.Payload.Amount         = amount

            msg.A    = 1
            msg.Long = 2
            return msg
        }
        """,
    )

    fun testMixedAssignmentOperators() = assertAligned(
        """
        package p

        func f() {
            a := 1
            b = 2
            c += 3
            if x := h(); x > 0 {
                y = 1
                zzz := 2
            }
        }
        """,
        """
        package p

        func f() {
            a := 1
            b  = 2
            c += 3
            if x := h(); x > 0 {
                y    = 1
                zzz := 2
            }
        }
        """,
    )

    fun testFunctionLiteralParameters() = assertAligned(
        """
        package p

        var f = g(func(
            id int,
            name string,
            createdAt time.Time,
        ) {
        })
        """,
        """
        package p

        var f = g(func(
            id        int,
            name      string,
            createdAt time.Time,
        ) {
        })
        """,
    )

    fun testFunctionParameters() = assertAligned(
        """
        package p

        func f(
            id int,
            name string,
            createdAt time.Time,
        ) {
        }
        """,
        """
        package p

        func f(
            id        int,
            name      string,
            createdAt time.Time,
        ) {
        }
        """,
    )

    fun testMethodParametersButNotReceiver() = assertAligned(
        """
        package p

        func (receiver *T) m(
            a int,
            bbbbbb string,
        ) {
        }
        """,
        """
        package p

        func (receiver *T) m(
            a      int,
            bbbbbb string,
        ) {
        }
        """,
    )

    fun testSeveralNamesInOneDeclaration() = assertAligned(
        """
        package p

        func f(
            a, b int,
            cccccc string,
            d, e, f float64,
        ) {
        }
        """,
        """
        package p

        func f(
            a, b    int,
            cccccc  string,
            d, e, f float64,
        ) {
        }
        """,
    )

    fun testVariadicTypeColumnStartsAtDots() = assertAligned(
        """
        package p

        func f(
            a int,
            rest ...string,
        ) {
        }
        """,
        """
        package p

        func f(
            a    int,
            rest ...string,
        ) {
        }
        """,
    )

    fun testBlankLineAndCommentLineSplitGroups() = assertAligned(
        """
        package p

        func f(
            a int,
            bbbbbb string,

            cc float64,
            d string,
            // note
            eeeeeeeee int,
            f int,
        ) {
        }
        """,
        """
        package p

        func f(
            a      int,
            bbbbbb string,

            cc float64,
            d  string,
            // note
            eeeeeeeee int,
            f         int,
        ) {
        }
        """,
    )

    fun testUnnamedParametersAreSkipped() = assertAligned(
        """
        package p

        func f(
            int,
            string,
        ) {
        }
        """,
        """
        package p

        func f(
            int,
            string,
        ) {
        }
        """,
    )

    fun testLineWithSeveralDeclarationsIsSkippedAndSplitsGroup() = assertAligned(
        """
        package p

        func f(
            a int,
            bbbbbb string,
            c int, d string,
            e int,
            fffffffff int,
        ) {
        }
        """,
        """
        package p

        func f(
            a      int,
            bbbbbb string,
            c int, d string,
            e         int,
            fffffffff int,
        ) {
        }
        """,
    )

    fun testFirstParameterOnTheOpeningLineIsSkipped() = assertAligned(
        """
        package p

        func f(a int,
            bbbbbb string,
            cc int,
        ) {
        }
        """,
        """
        package p

        func f(a int,
            bbbbbb string,
            cc     int,
        ) {
        }
        """,
    )

    fun testMultiLineFuncTypeParameterEndsGroup() = assertAligned(
        """
        package p

        func f(
            a int,
            bbbbbb func(
                x int,
                yyyy string,
            ) error,
            cc float64,
            ddddddddd string,
        ) {
        }
        """,
        """
        package p

        func f(
            a      int,
            bbbbbb func(
                x int,
                yyyy string,
            ) error,
            cc        float64,
            ddddddddd string,
        ) {
        }
        """,
    )

    fun testNamesSplitOverLinesAreNotAligned() = assertAligned(
        """
        package p

        func f(
            a int,
            bb,
            ccccccccc int,
            d string,
        ) {
        }
        """,
        """
        package p

        func f(
            a int,
            bb,
            ccccccccc int,
            d string,
        ) {
        }
        """,
    )

    fun testInterfaceMethodParameters() = assertAligned(
        """
        package p

        type I interface {
            M(
                ctx context.Context,
                project, field, afterInternalID string,
                limit int,
            ) ([]User, error)
        }
        """,
        """
        package p

        type I interface {
            M(
                ctx                             context.Context,
                project, field, afterInternalID string,
                limit                           int,
            ) ([]User, error)
        }
        """,
    )

    fun testResultsAndFuncTypesAreOutOfScope() = assertAligned(
        """
        package p

        func f() (
            a int,
            bbbbbb string,
        ) {
            return
        }

        type F func(
            a int,
            bbbbbb string,
        )
        """,
        """
        package p

        func f() (
            a int,
            bbbbbb string,
        ) {
            return
        }

        type F func(
            a int,
            bbbbbb string,
        )
        """,
    )

    fun testWidthIsCellsTimesExactSpaceWidth() {
        align(
            """
            package p

            func f(
                a int,
                bbbbbb string,
            ) {
            }
            """,
        )
        val inlay = myFixture.editor.inlayModel
            .getInlineElementsInRange(0, myFixture.editor.document.textLength, SpaceRenderer::class.java)
            .single()
        assertEquals(5, inlay.renderer.cells)
        assertEquals(Math.round(5 * plainSpaceWidth(myFixture.editor)), inlay.widthInPixels)
    }

    fun testDocumentTextIsNeverChanged() {
        val source = tabs(
            """
            package p

            func f(
                a int,
                bbbbbb string,
            ) {
            }
            """,
        )
        align(source)
        assertEquals(source, myFixture.editor.document.text)
    }

    fun testSpacesBeforeATrailingCommentAbsorbThePadding() = assertAligned(
        """
        package p

        func f() {
            variable1 = 1 // this is 1
            var2 = 2      // this is 2
            v3 := 3       /* three */
        }
        """,
        """
        package p

        func f() {
            variable1 = 1 // this is 1
            var2      = 2 // this is 2
            v3       := 3 /* three */
        }
        """,
    )

    fun testTooFewSpacesBeforeATrailingCommentHideNothing() = assertAligned(
        """
        package p

        func f() {
            variable1 = 1 // this is 1
            var2 = 2     // only N spaces
            v3 = 3 // one space
        }
        """,
        """
        package p

        func f() {
            variable1 = 1 // this is 1
            var2      = 2     // only N spaces
            v3        = 3 // one space
        }
        """,
    )

    fun testSpacesBeforeATrailingCommentOfAParameter() = assertAligned(
        """
        package p

        func f(
            a int,         // a
            bbbbbb string, // b
            c bool,
        ) {
        }
        """,
        """
        package p

        func f(
            a      int,    // a
            bbbbbb string, // b
            c      bool,
        ) {
        }
        """,
    )

    fun testHiddenSpacesSurviveCodeFoldingUpdate() {
        val source = tabs(
            """
            package p

            func f() {
                variable1 = 1 // this is 1
                var2 = 2      // this is 2
            }
            """,
        )
        val expected = source.replace("var2 = 2      //", "var2      = 2 //")
        assertEquals(expected, align(source))
        CodeFoldingManager.getInstance(project).updateFoldRegions(myFixture.editor)
        assertEquals(expected, display())
        myFixture.editor.foldingModel.runBatchFoldingOperation {
            myFixture.editor.foldingModel.allFoldRegions.forEach { it.isExpanded = true }
        }
        assertEquals(expected, display())

        InlayApplier.clear(myFixture.editor)
        assertEquals(source, display())
        assertEquals(emptyList<FoldRegion>(), InlayApplier.hiddenRegions(myFixture.editor))
    }

    fun testLifecycleHiddenSpacesFollowEdits() {
        val source = tabs(
            """
            package p

            func f() {
                variable1 = 1 // this is 1
                var2 = 2      // this is 2
            }
            """,
        )
        myFixture.configureByText("a.go", source)
        waitForDisplay(source.replace("var2 = 2      //", "var2      = 2 //"))

        // A shorter longest name needs less padding, so fewer spaces are hidden.
        WriteCommandAction.runWriteCommandAction(project) {
            val doc = myFixture.editor.document
            val at = doc.text.indexOf("variable1")
            doc.replaceString(at, at + "variable1".length, "var123")
        }
        waitForDisplay(source.replace("variable1", "var123").replace("var2 = 2      //", "var2   = 2    //"))
    }

    private fun waitForDisplay(expected: String) =
        PlatformTestUtil.waitWithEventsDispatching("expected:\n$expected\nbut was:\n${display()}", { display() == expected }, 10)

    fun testLifecycleInitialTypingUndoRedo() {
        val source = tabs(
            """
            package p

            func f(
                a int,
                bbbbbb string,
            ) {
            }
            """,
        )
        myFixture.configureByText("a.go", source)
        waitForDisplay(source.replace("\ta int", "\ta      int"))

        val newName = "ccccccccc"
        val caretAt = myFixture.editor.document.text.indexOf("a int") + 1
        myFixture.editor.caretModel.moveToOffset(caretAt)
        myFixture.type(newName.drop(1))
        // "aXXXXXXXX int" is now the longest name
        waitForDisplay(
            source.replace("\ta int", "\ta${newName.drop(1)} int").replace("bbbbbb string", "bbbbbb    string"),
        )

        val textEditor = FileEditorManager.getInstance(project).getSelectedEditor(myFixture.file.virtualFile) as TextEditor
        val undo = UndoManager.getInstance(project)
        undo.undo(textEditor)
        waitForDisplay(source.replace("\ta int", "\ta      int"))
        undo.redo(textEditor)
        waitForDisplay(
            source.replace("\ta int", "\ta${newName.drop(1)} int").replace("bbbbbb string", "bbbbbb    string"),
        )
    }

    /** Unloading the plugin detaches every editor; loading it again aligns the editors that were already open. */
    fun testDynamicUnloadAndLoadWithOpenEditor() {
        val source = tabs(
            """
            package p

            func f(
                a int,
                bbbbbb string,
            ) {
            }
            """,
        )
        val aligned = source.replace("\ta int", "\ta      int")
        myFixture.configureByText("a.go", source)
        waitForDisplay(aligned)

        EditorFactory.getInstance().allEditors.forEach(EditorFormatter::detach)
        assertEquals(source, display())

        EditorFactory.getInstance().allEditors.forEach(EditorFormatter::attach)
        waitForDisplay(aligned)

        // attaching again must not stack a second formatter
        EditorFactory.getInstance().allEditors.forEach(EditorFormatter::attach)
        waitForDisplay(aligned)
    }

    /** A diff-kind editor over a document without PSI, as a VCS revision side is. */
    private fun <T> withDiffEditor(text: String, type: FileType, name: String, body: (Editor) -> T): T {
        val document = EditorFactory.getInstance().createDocument(text)
        val editor = EditorFactory.getInstance().createEditor(document, project, EditorKind.DIFF)
        try {
            (editor as EditorEx).setFile(LightVirtualFile(name, type, text))
            return body(editor)
        } finally {
            EditorFactory.getInstance().releaseEditor(editor)
        }
    }

    fun testDiffEditorWithoutPsiIsAligned() {
        val source = tabs(
            """
            package p

            func f(
                a int,
                bbbbbb string,
            ) {
            }
            """,
        )
        withDiffEditor(source, GoFileType.INSTANCE, "a.go") { editor ->
            val expected = source.replace("\ta int", "\ta      int")
            PlatformTestUtil.waitWithEventsDispatching("expected:\n$expected\nbut was:\n${display(editor)}", { display(editor) == expected }, 10)
            assertEquals(source, editor.document.text)
        }
    }

    fun testDiffEditorOfNonGoFileIsLeftAlone() {
        val source = "func f(\n\ta int,\n\tbbbbbb string,\n) {\n}\n"
        withDiffEditor(source, PlainTextFileType.INSTANCE, "a.txt") { editor ->
            PlatformTestUtil.dispatchAllEventsInIdeEventQueue()
            Thread.sleep(500)
            PlatformTestUtil.dispatchAllEventsInIdeEventQueue()
            assertEquals(source, display(editor))
        }
    }
}
