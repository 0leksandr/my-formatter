package myformatter

import com.intellij.openapi.util.TextRange

/**
 * A declaration (a parameter, an assignment) as plain data. Lines are 0-based document lines.
 * The aligned cell is what members of a group are padded to line up: the type of a Go parameter,
 * the `$name` of a PHP one, the end of the operator of an assignment.
 */
data class Decl(
    val firstLine: Int,
    val lastLine: Int,
    /** Line where the aligned cell starts. */
    val alignLine: Int,
    /** Where the padding goes: the start of the aligned cell. */
    val alignOffset: Int,
    /** Characters from the start of the aligned cell's line to the column the cell must line up at. */
    val alignColumn: Int,
    val named: Boolean,
    /** Only whitespace precedes the declaration on its first line. */
    val startsLine: Boolean,
    /** The spaces between the aligned line's code and its trailing comment, if it has one; see [trailingCommentGap]. */
    val commentGap: TextRange? = null,
)

/** One aligned cell of a group. [line] is the cell's document line: padding of an earlier cell on it shifts this one. */
data class Member(val line: Int, val alignOffset: Int, val alignColumn: Int, val commentGap: TextRange? = null)

/**
 * Splits declarations into alignment groups the way gofmt + text/tabwriter treats
 * struct fields: a group is a run of declarations on consecutive lines, and
 * anything without an aligned name cell (blank or comment line, unnamed or
 * multi-declaration line, names split over lines) ends the run. The first line of
 * a multi-line declaration still joins the run, but the next declaration starts a
 * new one.
 */
fun groupDecls(decls: List<Decl>): List<List<Member>> {
    val groups = mutableListOf<List<Member>>()
    var current = mutableListOf<Member>()
    var prevLastLine = -1

    fun flush() {
        if (current.isNotEmpty()) groups += current
        current = mutableListOf()
    }

    decls.forEachIndexed { i, d ->
        if (!isAlignable(decls, i)) {
            flush()
            return@forEachIndexed
        }
        if (current.isNotEmpty() && d.firstLine != prevLastLine + 1) flush()
        current += Member(d.alignLine, d.alignOffset, d.alignColumn, d.commentGap)
        prevLastLine = d.lastLine
        if (d.lastLine > d.firstLine) flush()
    }
    flush()
    return groups
}

private fun isAlignable(decls: List<Decl>, i: Int): Boolean {
    val d = decls[i]
    return d.named &&
        d.startsLine &&
        d.alignLine == d.firstLine &&
        (i == 0 || decls[i - 1].lastLine < d.firstLine) &&
        (i == decls.lastIndex || decls[i + 1].firstLine > d.lastLine)
}
