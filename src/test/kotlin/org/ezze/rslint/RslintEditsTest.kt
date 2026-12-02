package org.ezze.rslint

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.editor.impl.DocumentImpl
import com.intellij.openapi.util.TextRange
import org.eclipse.lsp4j.Position
import org.eclipse.lsp4j.Range
import org.eclipse.lsp4j.TextEdit
import org.ezze.rslint.fix.applyTextEdits

class RslintEditsTest : RslintTestCase() {
    fun `test messages follow the ESLint format`() {
        assertEquals("Rslint: Unexpected var. (no-var)", formatMessage("[no-var] Unexpected var."))
        assertEquals("Rslint: Delete `⏎` (oxfmt/oxfmt)", formatMessage("[oxfmt/oxfmt] Delete `⏎`"))
        assertEquals("Rslint: Config error", formatMessage("Config error"))
    }

    fun `test line break problems are moved to the line end`() {
        val document = DocumentImpl("\nimport x from 'x';\n  \n")

        assertEquals(TextRange(0, 0), lineEndRangeForInvisibleWhitespace(document, TextRange(0, 1)))
        assertEquals(TextRange(22, 22), lineEndRangeForInvisibleWhitespace(document, TextRange(20, 23)))
    }

    fun `test trailing whitespace problems are moved to the line end`() {
        val document = DocumentImpl("const a = 1;   \n")

        assertEquals(TextRange(15, 15), lineEndRangeForInvisibleWhitespace(document, TextRange(12, 15)))
    }

    fun `test visible problems keep their range`() {
        val document = DocumentImpl("const a  = 1;\n")

        assertNull(lineEndRangeForInvisibleWhitespace(document, TextRange(7, 9)))
        assertNull(lineEndRangeForInvisibleWhitespace(document, TextRange(0, 5)))
    }

    fun `test disable comments get the indentation of the disabled line`() {
        val document = DocumentImpl("class A {\n  \tb = 2;\n}\n")
        val disableComment = insertion(1, "// rslint-disable-next-line no-var\n")
        val otherInsertion = insertion(1, "const c = 3;\n")

        indentDisableNextLineComments(document, listOf(disableComment, otherInsertion))

        assertEquals("  \t// rslint-disable-next-line no-var\n", disableComment.newText)
        assertEquals("const c = 3;\n", otherInsertion.newText)
    }

    fun `test text edits are applied from the end of the document`() {
        val document = DocumentImpl("var a = 1;\nvar b = 2;\n")
        val edits = listOf(
            TextEdit(Range(Position(0, 0), Position(0, 3)), "let"),
            TextEdit(Range(Position(1, 0), Position(1, 3)), "const"),
        )

        WriteCommandAction.runWriteCommandAction(project) { applyTextEdits(document, edits) }

        assertEquals("let a = 1;\nconst b = 2;\n", document.text)
    }

    fun `test whole document replacement is applied`() {
        val document = DocumentImpl("class A {\n  a = 1;\n\n  b = 2;\n}\n")
        val edit = TextEdit(Range(Position(0, 0), Position(5, 0)), "class A {\n  a = 1;\n  b = 2;\n}\n")

        WriteCommandAction.runWriteCommandAction(project) { applyTextEdits(document, listOf(edit)) }

        assertEquals("class A {\n  a = 1;\n  b = 2;\n}\n", document.text)
    }

    private fun insertion(line: Int, text: String): TextEdit = TextEdit(Range(Position(line, 0), Position(line, 0)), text)
}
