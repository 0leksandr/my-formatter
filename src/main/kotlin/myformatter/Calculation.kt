package myformatter

import com.intellij.openapi.util.TextRange

/**
 * [extraCells] of padding at [offset]. [hidden] is the part of the spaces before the line's trailing comment that is
 * folded away so that the comment keeps its column; null when there is no such comment or too few spaces in front of it.
 */
data class InlayPlan(val offset: Int, val extraCells: Int, val hidden: TextRange? = null)

/**
 * Pads every member to the widest column of its group. A line can hold cells of several groups (a PHP property's
 * `$name` and its `=`), and a cell is measured after the padding of the cells before it on its line, so the padding is
 * recomputed until it settles; each round fixes at least one more cell per line, from the left.
 */
fun calculateInlays(groups: List<List<Member>>): List<InlayPlan> {
    val members = groups.flatten()
    var padding = emptyMap<Member, Int>()
    repeat(members.size + 1) {
        val next = padGroups(groups, padding)
        if (next == padding) return plansFor(next)
        padding = next
    }
    return plansFor(padding)
}

private fun padGroups(groups: List<List<Member>>, padding: Map<Member, Int>): Map<Member, Int> =
    groups.flatMap { group ->
        val columns = group.map { m -> m.alignColumn + paddingBefore(m, padding) }
        val widest = columns.maxOrNull() ?: return@flatMap emptyList()
        group.zip(columns).mapNotNull { (m, column) -> if (widest > column) m to widest - column else null }
    }.toMap()

/** The padding of the cells that come before [m] on its line. */
private fun paddingBefore(m: Member, padding: Map<Member, Int>): Int =
    padding.entries.sumOf { (other, cells) -> if (other.line == m.line && other.alignOffset < m.alignOffset) cells else 0 }

/** The padding of every cell on a line comes out of the spaces before that line's trailing comment. */
private fun plansFor(padding: Map<Member, Int>): List<InlayPlan> {
    val paddingPerGap = padding.entries.filter { it.key.commentGap != null }
        .groupBy({ it.key.commentGap!! }, { it.value })
        .mapValues { (_, cells) -> cells.sum() }
    return padding.map { (m, cells) ->
        InlayPlan(m.alignOffset, cells, m.commentGap?.let { gap -> hiddenSpaces(gap, paddingPerGap.getValue(gap)) })
    }
}

/** [extra] spaces of [gap], provided at least one is left between the code and the comment. */
private fun hiddenSpaces(gap: TextRange, extra: Int): TextRange? =
    if (gap.length > extra) TextRange(gap.startOffset, gap.startOffset + extra) else null
