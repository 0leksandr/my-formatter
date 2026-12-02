package myformatter

import com.intellij.openapi.editor.Document
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiTreeUtil

/**
 * The run of spaces (not tabs) between the code on [line] and the comment that ends it, e.g. the `   ` in
 * `a = 1   // one`. Null when the line does not end with a comment that starts on it, or nothing but spaces precedes it.
 */
fun trailingCommentGap(file: PsiFile, doc: Document, line: Int): TextRange? {
    val text = doc.charsSequence
    val lineStart = doc.getLineStartOffset(line)
    var end = doc.getLineEndOffset(line)
    while (end > lineStart && text[end - 1].isWhitespace()) end--
    if (end == lineStart) return null
    val comment = PsiTreeUtil.getParentOfType(file.findElementAt(end - 1), PsiComment::class.java, false) ?: return null
    val commentStart = comment.textRange.startOffset
    if (commentStart < lineStart) return null
    var gapStart = commentStart
    while (gapStart > lineStart && text[gapStart - 1] == ' ') gapStart--
    if (gapStart == commentStart || text.subSequence(lineStart, gapStart).isBlank()) return null
    return TextRange(gapStart, commentStart)
}
