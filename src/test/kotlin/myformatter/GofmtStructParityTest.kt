package myformatter

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Each case is a struct body written with single spaces next to the output of
 * `gofmt` for it. Rendering the computed inlays as spaces must reproduce gofmt.
 */
class GofmtStructParityTest {
    private fun check(input: String, gofmt: String) {
        val lines = input.trimIndent().lines().map { "\t$it" }
        val decls = parseDecls(lines)
        val plan = calculateInlays(groupDecls(decls)).associateBy { it.offset }
        val out = StringBuilder()
        var offset = 0
        for (c in lines.joinToString("\n")) {
            plan[offset]?.let { out.append(" ".repeat(it.extraCells)) }
            out.append(c)
            offset++
        }
        assertEquals(gofmt.trimIndent().lines().joinToString("\n") { "\t$it" }, out.toString())
    }

    @Test fun basic() = check(
        """
        a int
        bbbbbb string
        cc float64
        """,
        """
        a      int
        bbbbbb string
        cc     float64
        """,
    )

    @Test fun blankLineSplits() = check(
        """
        a int
        bbbbbb string

        cc float64
        d string
        """,
        """
        a      int
        bbbbbb string

        cc float64
        d  string
        """,
    )

    @Test fun commentLineSplits() = check(
        """
        a int
        // comment
        bbbbbb string
        cc float64
        """,
        """
        a int
        // comment
        bbbbbb string
        cc     float64
        """,
    )

    @Test fun twoLineCommentSplits() = check(
        """
        a int
        // c1
        // c2
        bbbbbb string
        cc float64
        """,
        """
        a int
        // c1
        // c2
        bbbbbb string
        cc     float64
        """,
    )

    @Test fun blockCommentLineSplits() = check(
        """
        a int
        /* c */
        bbbbbb string
        cc float64
        """,
        """
        a int
        /* c */
        bbbbbb string
        cc     float64
        """,
    )

    @Test fun trailingCommentsDoNotMatter() = check(
        """
        a int // x
        bbbbbb string // y
        cc float64
        """,
        """
        a      int // x
        bbbbbb string // y
        cc     float64
        """,
    )

    @Test fun trailingCommentOnLastLineIsIgnored() = check(
        """
        a int
        bbbbbb string
        cc float64
        // trailing comment at end
        """,
        """
        a      int
        bbbbbb string
        cc     float64
        // trailing comment at end
        """,
    )

    @Test fun commentsBetweenSplitIndependently() = check(
        """
        a int
        bbbbbb string // t
        // c
        cc float64
        ddddddddd string
        // c2
        e int
        """,
        """
        a      int
        bbbbbb string // t
        // c
        cc        float64
        ddddddddd string
        // c2
        e int
        """,
    )

    @Test fun commentThenBlank() = check(
        """
        a int
        bbbbbbbb string
        // c

        cc float64
        """,
        """
        a        int
        bbbbbbbb string
        // c

        cc float64
        """,
    )

    @Test fun embeddedFieldSplits() = check(
        """
        a int
        bbbbbb string
        Foo
        cc float64
        ddddddddd string
        """,
        """
        a      int
        bbbbbb string
        Foo
        cc        float64
        ddddddddd string
        """,
    )

    // gofmt also aligns the tag / comment column; only the type column is in scope.
    @Test fun tagsDoNotMatter() = check(
        """
        a int `x`
        bbbbbb string `y`
        cc float64
        """,
        """
        a      int `x`
        bbbbbb string `y`
        cc     float64
        """,
    )

    @Test fun multipleNamesOnOneLine() = check(
        """
        a, b int
        cccccc string
        d, e, f float64
        """,
        """
        a, b    int
        cccccc  string
        d, e, f float64
        """,
    )

    @Test fun multiLineTypeFirstLineJoinsPreviousGroupAndNextStartsNew() = check(
        """
        a int
        bbbbbb struct {
        	x int
        }
        cc float64
        ddddddddd string
        """,
        """
        a      int
        bbbbbb struct {
        	x int
        }
        cc        float64
        ddddddddd string
        """,
    )

    @Test fun multiLineFuncType() = check(
        """
        a int
        bbbbbb func(
        	x int,
        ) error
        cc float64
        ddddddddd string
        """,
        """
        a      int
        bbbbbb func(
        	x int,
        ) error
        cc        float64
        ddddddddd string
        """,
    )

    @Test fun twoConsecutiveMultiLineDecls() = check(
        """
        a int
        bbbbbb struct {
        	x int
        }
        cc struct {
        	y int
        }
        ddddddddd string
        e int
        """,
        """
        a      int
        bbbbbb struct {
        	x int
        }
        cc struct {
        	y int
        }
        ddddddddd string
        e         int
        """,
    )

    @Test fun multiLineDeclFirst() = check(
        """
        a struct {
        	x int
        }
        bbbbbb string
        cc float64
        """,
        """
        a struct {
        	x int
        }
        bbbbbb string
        cc     float64
        """,
    )

    @Test fun multiLineDeclLast() = check(
        """
        a int
        bbbbbb string
        cc struct {
        	x int
        }
        """,
        """
        a      int
        bbbbbb string
        cc     struct {
        	x int
        }
        """,
    )

    @Test fun trailingCommentAfterMultiLineDecl() = check(
        """
        a int
        bbbbbb struct {
        	x int
        } // trailing
        cc float64
        d string
        """,
        """
        a      int
        bbbbbb struct {
        	x int
        } // trailing
        cc float64
        d  string
        """,
    )

    @Test fun namesSplitOverLinesAreNotAlignedAndSplitGroups() = check(
        """
        a int
        bb,
        ccccccccc int
        d string
        """,
        """
        a int
        bb,
        ccccccccc int
        d string
        """,
    )

    @Test fun namesSplitFollowedByNormalDecls() = check(
        """
        x int
        a,
        b int
        cccccccc string
        d int
        """,
        """
        x int
        a,
        b int
        cccccccc string
        d        int
        """,
    )

    @Test fun singleFieldNeedsNothing() = check(
        "aaaaaaaa int",
        "aaaaaaaa int",
    )

    @Test fun widthIsCountedInCharacters() = check(
        """
        日本 int
        bbbbbb string
        """,
        """
        日本     int
        bbbbbb string
        """,
    )

    // gofmt cannot express these: several declarations on one line. The line is
    // skipped and splits the group.
    @Test fun multiDeclarationLineIsSkippedAndSplits() {
        val lines = listOf("\ta int,", "\tbbbbbb string,", "\tc int, d string,", "\te int,", "\tfffffffff int,")
        val plan = calculateInlays(groupDecls(parseDecls(lines)))
        val offsets = lineOffsets(lines)
        assertEquals(
            listOf(
                InlayPlan(offsets[0] + 3, 5),
                InlayPlan(offsets[3] + 3, 8),
            ),
            plan,
        )
    }

    @Test fun declNotStartingItsLineIsSkippedAndSplits() {
        val lines = listOf("func f(a int,", "\tbbbbbb string,", "\tcc int,", ")")
        val plan = calculateInlays(groupDecls(parseDecls(lines)))
        val offsets = lineOffsets(lines)
        assertEquals(listOf(InlayPlan(offsets[2] + 4, 4)), plan)
    }

    @Test fun unnamedParametersAreSkipped() {
        val lines = listOf("\tint,", "\tstring,")
        assertEquals(emptyList<InlayPlan>(), calculateInlays(groupDecls(parseDecls(lines))))
    }
}
