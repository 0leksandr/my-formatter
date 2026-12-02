package myformatter

import com.intellij.openapi.util.TextRange

/**
 * [extraCells] of padding at [offset]. [hidden] is the part of the spaces before the line's trailing comment that is
 * folded away so that the comment keeps its column; null when there is no such comment or too few spaces in front of it.
 */
data class InlayPlan(val offset: Int, val extraCells: Int, val hidden: TextRange? = null)

fun calculateInlays(groups: List<List<Member>>): List<InlayPlan> =
    groups.flatMap { group ->
        val widest = group.maxOfOrNull { it.alignColumn } ?: return@flatMap emptyList()
        group.mapNotNull { m ->
            val extra = widest - m.alignColumn
            if (extra > 0) InlayPlan(m.alignOffset, extra, hiddenSpaces(m.commentGap, extra)) else null
        }
    }

/** [extra] spaces of [gap], provided at least one is left between the code and the comment. */
private fun hiddenSpaces(gap: TextRange?, extra: Int): TextRange? =
    if (gap != null && gap.length > extra) TextRange(gap.startOffset, gap.startOffset + extra) else null
