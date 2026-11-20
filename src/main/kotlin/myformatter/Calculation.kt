package myformatter

data class InlayPlan(val offset: Int, val extraCells: Int)

fun calculateInlays(groups: List<List<Member>>): List<InlayPlan> =
    groups.flatMap { group ->
        val widest = group.maxOfOrNull { it.alignColumn } ?: return@flatMap emptyList()
        group.mapNotNull { m ->
            val extra = widest - m.alignColumn
            if (extra > 0) InlayPlan(m.alignOffset, extra) else null
        }
    }
