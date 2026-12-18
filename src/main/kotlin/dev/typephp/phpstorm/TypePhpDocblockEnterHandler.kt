package dev.typephp.phpstorm

import com.intellij.codeInsight.editorActions.enter.EnterHandlerDelegate
import com.intellij.codeInsight.editorActions.enter.EnterHandlerDelegateAdapter
import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.actionSystem.EditorActionHandler
import com.intellij.openapi.util.Ref
import com.intellij.psi.PsiFile

internal class TypePhpDocblockEnterHandler : EnterHandlerDelegateAdapter() {
    override fun preprocessEnter(
        file: PsiFile,
        editor: Editor,
        caretOffset: Ref<Int>,
        caretAdvance: Ref<Int>,
        dataContext: DataContext,
        originalHandler: EditorActionHandler?,
    ): EnterHandlerDelegate.Result {
        if (!file.name.endsWith(".tphp", ignoreCase = true)) {
            return EnterHandlerDelegate.Result.Continue
        }

        val document = editor.document
        val offset = caretOffset.get()
        val lineNumber = document.getLineNumber(offset)
        val lineStart = document.getLineStartOffset(lineNumber)
        val lineEnd = document.getLineEndOffset(lineNumber)

        val before = document.charsSequence.subSequence(lineStart, offset).toString()
        val after = document.charsSequence.subSequence(offset, lineEnd).toString()

        if (DOCBLOCK_START.matches(before)) {
            val baseIndent = before.takeWhile { it == ' ' || it == '\t' }
            if (DOCBLOCK_CLOSE_AFTER.matches(after)) {
                val trimmedAfter = after.trimStart()
                val middle = "\n$baseIndent * "
                val insertion = "$middle\n$baseIndent $trimmedAfter"
                document.replaceString(offset, lineEnd, insertion)
                editor.caretModel.moveToOffset(offset + middle.length)
                return EnterHandlerDelegate.Result.Stop
            }

            val middle = "\n$baseIndent * "
            val hasCloseBelow = hasClosingCommentBelow(document.charsSequence, lineEnd)
            val insertion = if (hasCloseBelow) middle else "$middle\n$baseIndent */"
            document.insertString(offset, insertion)
            editor.caretModel.moveToOffset(offset + middle.length)
            return EnterHandlerDelegate.Result.Stop
        }

        if (DOCBLOCK_LINE.matches(before)) {
            val starIndent = before.takeWhile { it == ' ' || it == '\t' }
            val insertion = "\n$starIndent* "
            document.insertString(offset, insertion)
            editor.caretModel.moveToOffset(offset + insertion.length)
            return EnterHandlerDelegate.Result.Stop
        }

        if (DOCBLOCK_END_LINE.matches(before)) {
            val starIndent = before.takeWhile { it == ' ' || it == '\t' }
            val baseIndent = if (starIndent.endsWith(' ')) starIndent.dropLast(1) else starIndent
            val insertion = "\n$baseIndent"
            document.insertString(offset, insertion)
            editor.caretModel.moveToOffset(offset + insertion.length)
            return EnterHandlerDelegate.Result.Stop
        }

        return EnterHandlerDelegate.Result.Continue
    }

    private fun hasClosingCommentBelow(text: CharSequence, fromOffset: Int): Boolean {
        var i = fromOffset
        while (i < text.length) {
            if (text[i] == '*' && i + 1 < text.length && text[i + 1] == '/') {
                return true
            }
            if (text[i] == '/' && i + 1 < text.length && text[i + 1] == '*') {
                return false
            }
            i++
        }
        return false
    }

    companion object {
        private val DOCBLOCK_START = Regex("^\\s*/\\*\\*(?!/)([^\\*]|\\*(?!/))*$")
        private val DOCBLOCK_CLOSE_AFTER = Regex("^\\s*\\*/$")
        private val DOCBLOCK_LINE = Regex("^[ \\t]* \\*(?: (?:[^\\*]|\\*(?!/))*)?$")
        private val DOCBLOCK_END_LINE = Regex("^[ \\t]* (?:\\*[^/]*)?\\*/\\s*$")
    }
}
