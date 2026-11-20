package myformatter

private val FIELD = Regex("""(?U)^(\s*)(\w+(?:, \w+)*) (\S.*)$""")
private val NAMES_ONLY = Regex("""(?U)^\s*\w+(?:, \w+)*,$""")

fun lineOffsets(lines: List<String>): List<Int> {
    var off = 0
    return lines.map { l -> off.also { off += l.length + 1 } }
}

/**
 * Minimal reader for declaration lists written one declaration per line:
 * `names type`, a lone name (unnamed), `names,` (names continued on the next
 * line), and several declarations separated by `, ` after a type are not
 * supported except via the explicit `c int, d string,` form below.
 */
fun parseDecls(lines: List<String>): List<Decl> {
    val offsets = lineOffsets(lines)
    val decls = mutableListOf<Decl>()
    var i = 0
    var pendingNamesLine = -1
    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("//") || trimmed.startsWith("/*") || trimmed == ")") {
            i++; continue
        }
        if (NAMES_ONLY.matches(line)) {
            if (pendingNamesLine < 0) pendingNamesLine = i
            i++; continue
        }
        val m = FIELD.matchEntire(line)
        if (trimmed.startsWith("func ")) {
            val typeStart = line.indexOf('(') + 1
            val first = line.substring(typeStart).substringBefore(' ')
            decls += Decl(i, i, i, offsets[i] + typeStart + first.length + 1, typeStart + first.length + 1, true, false)
            i++; continue
        }
        if (m == null) {
            decls += Decl(i, i, i, offsets[i], 0, named = false, startsLine = true)
            i++; continue
        }
        val firstLine = if (pendingNamesLine >= 0) pendingNamesLine else i
        pendingNamesLine = -1
        val indent = m.groupValues[1].length
        val names = m.groupValues[2]
        val typeStart = indent + names.length + 1
        var lastLine = i
        var depth = 0
        for (c in line) { if (c == '{' || c == '(') depth++ else if (c == '}' || c == ')') depth-- }
        while (depth > 0 && lastLine + 1 < lines.size) {
            lastLine++
            for (c in lines[lastLine]) { if (c == '{' || c == '(') depth++ else if (c == '}' || c == ')') depth-- }
        }
        // "c int, d string," style: a second declaration on the same line
        val rest = m.groupValues[3].trimEnd(',')
        val second = Regex("""^(\S+), (\w+) (\S.*)$""").matchEntire(rest)
        if (second != null) {
            val firstType = second.groupValues[1]
            decls += Decl(i, i, i, offsets[i] + typeStart, typeStart, true, true)
            val col2 = typeStart + firstType.length + 2 + second.groupValues[2].length + 1
            decls += Decl(i, i, i, offsets[i] + col2, col2, true, false)
        } else {
            val startsLine = line.substring(0, indent).isBlank()
            decls += Decl(
                firstLine, lastLine, i, offsets[i] + typeStart, typeStart,
                named = true, startsLine = startsLine,
            )
        }
        i = lastLine + 1
    }
    return decls
}
