package org.ezze.rslint

import com.intellij.codeInsight.intention.IntentionAction
import com.intellij.lang.annotation.AnnotationHolder
import com.intellij.openapi.editor.Document
import com.intellij.openapi.util.TextRange
import com.intellij.platform.lsp.api.customization.LspDiagnosticsSupport
import com.intellij.psi.PsiDocumentManager
import org.eclipse.lsp4j.Diagnostic

private val RULE_PREFIX = Regex("""^\[([^\]]+)] """)

class RslintDiagnosticsSupport : LspDiagnosticsSupport() {
    override fun getMessage(diagnostic: Diagnostic): String = formatMessage(super.getMessage(diagnostic))

    override fun getTooltip(diagnostic: Diagnostic): String = formatMessage(super.getTooltip(diagnostic))

    override fun createAnnotation(
        holder: AnnotationHolder,
        diagnostic: Diagnostic,
        textRange: TextRange,
        quickFixes: List<IntentionAction>,
    ) {
        val file = holder.currentAnnotationSession.file
        val document = PsiDocumentManager.getInstance(file.project).getDocument(file)
        val range = document?.let { lineEndRangeForInvisibleWhitespace(it, textRange) } ?: textRange
        super.createAnnotation(holder, diagnostic, range, quickFixes)
    }

    // Rslint reports "[rule] message"; this matches the IDE's "ESLint: message (rule)" format.
    private fun formatMessage(message: String): String {
        val match = RULE_PREFIX.find(message) ?: return "Rslint: $message"
        return "Rslint: ${message.substring(match.range.last + 1)} (${match.groupValues[1]})"
    }

    // Formatting problems covering only line breaks or trailing whitespace have nothing to underline,
    // so they are moved to the end of their first line, where the IDE draws an after-end-of-line marker.
    private fun lineEndRangeForInvisibleWhitespace(document: Document, range: TextRange): TextRange? {
        if (range.isEmpty || range.endOffset > document.textLength) {
            return null
        }
        val text = document.getText(range)
        val trailing = range.endOffset == document.getLineEndOffset(document.getLineNumber(range.endOffset))
        if (text.isNotBlank() || (!text.contains('\n') && !trailing)) {
            return null
        }
        return TextRange.from(document.getLineEndOffset(document.getLineNumber(range.startOffset)), 0)
    }
}
