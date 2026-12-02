package myformatter

import com.intellij.openapi.editor.Editor
import com.intellij.psi.PsiDocumentManager
import com.intellij.testFramework.fixtures.BasePlatformTestCase

class PhpFormatterPlatformTest : BasePlatformTestCase() {
    private fun display(editor: Editor = myFixture.editor) = renderedText(editor)

    private fun align(source: String): String {
        myFixture.configureByText("a.php", source.trimIndent())
        val doc = myFixture.editor.document
        val file = PsiDocumentManager.getInstance(project).getPsiFile(doc)!!
        InlayApplier.apply(myFixture.editor, calculateInlays(PhpSupport().collect(file, doc)))
        return display()
    }

    private fun assertAligned(source: String, expected: String) = assertEquals(expected.trimIndent(), align(source))

    override fun tearDown() {
        try {
            FormatterSettings.getInstance().alignParameters = true
            FormatterSettings.getInstance().alignAssignments = true
        } finally {
            super.tearDown()
        }
    }

    private fun paddedAt(): List<Char> {
        myFixture.configureByText(
            "a.php",
            "<?php\nfunction f(\n    int ${'$'}a,\n    string ${'$'}bbb,\n) {\n    ${'$'}x = 1;\n    ${'$'}yyy .= 2;\n}\n",
        )
        val doc = myFixture.editor.document
        val file = PsiDocumentManager.getInstance(project).getPsiFile(doc)!!
        return calculateInlays(PhpSupport().collect(file, doc)).map { doc.text[it.offset] }.sorted()
    }

    fun testBothAreOnByDefault() = assertEquals(listOf('$', '='), paddedAt())

    fun testParametersOff() {
        FormatterSettings.getInstance().alignParameters = false
        assertEquals(listOf('='), paddedAt())
    }

    fun testAssignmentsOff() {
        FormatterSettings.getInstance().alignAssignments = false
        assertEquals(listOf('$'), paddedAt())
    }

    fun testConsecutiveAssignments() = assertAligned(
        """
        <?php
        function f() {
            ${'$'}a = 1;
            ${'$'}this->name .= 2;
            ${'$'}bb ??= 3;
            foo(${'$'}x = 1);

            ${'$'}c = 4;
            ${'$'}dd = 5;
        }
        """,
        """
        <?php
        function f() {
            ${'$'}a           = 1;
            ${'$'}this->name .= 2;
            ${'$'}bb        ??= 3;
            foo(${'$'}x = 1);

            ${'$'}c  = 4;
            ${'$'}dd = 5;
        }
        """,
    )

    fun testSpacesBeforeATrailingCommentAbsorbThePadding() = assertAligned(
        """
        <?php
        function f(
            int ${'$'}id,      // id
            string ${'$'}name, # name
        ) {
            ${'$'}variable1 = 1; // this is 1
            ${'$'}var2 = 2;      /* this is 2 */
        }
        """,
        """
        <?php
        function f(
            int    ${'$'}id,   // id
            string ${'$'}name, # name
        ) {
            ${'$'}variable1 = 1; // this is 1
            ${'$'}var2      = 2; /* this is 2 */
        }
        """,
    )

    fun testFunctionParameters() = assertAligned(
        """
        <?php
        function f(
            int ${'$'}id,
            string ${'$'}name,
            ?DateTime ${'$'}createdAt,
        ) {
        }
        """,
        """
        <?php
        function f(
            int       ${'$'}id,
            string    ${'$'}name,
            ?DateTime ${'$'}createdAt,
        ) {
        }
        """,
    )

    fun testClosureAndArrowFunctionParameters() = assertAligned(
        """
        <?php
        ${'$'}f = function (
            int ${'$'}id,
            ?DateTime ${'$'}createdAt,
        ) use (${'$'}x) {
        };
        ${'$'}g = fn(
            int ${'$'}id,
            ?DateTime ${'$'}createdAt,
        ) => ${'$'}id;
        """,
        """
        <?php
        ${'$'}f = function (
            int       ${'$'}id,
            ?DateTime ${'$'}createdAt,
        ) use (${'$'}x) {
        };
        ${'$'}g = fn(
            int       ${'$'}id,
            ?DateTime ${'$'}createdAt,
        ) => ${'$'}id;
        """,
    )

    fun testConstructorPromotionAlignsTheNameColumn() = assertAligned(
        """
        <?php
        class A {
            public function __construct(
                private readonly int ${'$'}id,
                string ${'$'}name,
            ) {
            }
        }
        """,
        """
        <?php
        class A {
            public function __construct(
                private readonly int ${'$'}id,
                string               ${'$'}name,
            ) {
            }
        }
        """,
    )

    fun testBlankLineSplitsGroups() = assertAligned(
        """
        <?php
        function f(
            int ${'$'}a,
            string ${'$'}bbbbbb,

            ?DateTime ${'$'}c,
            int ${'$'}d,
        ) {
        }
        """,
        """
        <?php
        function f(
            int    ${'$'}a,
            string ${'$'}bbbbbb,

            ?DateTime ${'$'}c,
            int       ${'$'}d,
        ) {
        }
        """,
    )

    fun testRegisteredThroughTheExtensionPoint() {
        myFixture.configureByText("a.php", "<?php\n")
        assertTrue(LanguageSupport.forFile(myFixture.file) is PhpSupport)
    }

    fun testSingleLineSignatureIsUntouched() = assertAligned(
        """
        <?php
        function f(int ${'$'}a, string ${'$'}b) {
        }
        """,
        """
        <?php
        function f(int ${'$'}a, string ${'$'}b) {
        }
        """,
    )
}
