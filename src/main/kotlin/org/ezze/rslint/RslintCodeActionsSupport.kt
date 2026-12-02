package org.ezze.rslint

import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.openapi.editor.Document
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.platform.lsp.api.LspClient
import com.intellij.platform.lsp.api.customization.LspCodeActionsSupport
import com.intellij.platform.lsp.api.customization.LspIntentionAction
import org.eclipse.lsp4j.CodeAction
import org.eclipse.lsp4j.TextEdit

private const val DISABLE_NEXT_LINE_COMMENT = "// rslint-disable-next-line "

class RslintCodeActionsSupport : LspCodeActionsSupport() {
    override fun createQuickFix(lspClient: LspClient, codeAction: CodeAction): LspIntentionAction? {
        indentDisableNextLineComments(lspClient, codeAction)
        return super.createQuickFix(lspClient, codeAction)
    }

    override fun createIntentionAction(lspClient: LspClient, codeAction: CodeAction): LspIntentionAction? {
        indentDisableNextLineComments(lspClient, codeAction)
        return super.createIntentionAction(lspClient, codeAction)
    }

    // Code actions are received on an LSP listener thread, so the document is read under a read action.
    private fun indentDisableNextLineComments(lspClient: LspClient, codeAction: CodeAction) = runReadActionBlocking {
        for ((uri, edits) in codeAction.edit?.changes.orEmpty()) {
            val file = lspClient.descriptor.findFileByUri(uri) ?: continue
            val document = FileDocumentManager.getInstance().getDocument(file) ?: continue
            indentDisableNextLineComments(document, edits)
        }
    }
}

// The server inserts disable comments at column 0 regardless of the indentation of the disabled line.
internal fun indentDisableNextLineComments(document: Document, edits: List<TextEdit>) {
    for (edit in edits) {
        val start = edit.range.start
        val inserting = edit.range.start == edit.range.end && start.character == 0
        if (!inserting || !edit.newText.startsWith(DISABLE_NEXT_LINE_COMMENT) || start.line >= document.lineCount) {
            continue
        }
        val lineStart = document.getLineStartOffset(start.line)
        val lineText = document.charsSequence.subSequence(lineStart, document.getLineEndOffset(start.line))
        edit.newText = lineText.takeWhile { it == ' ' || it == '\t' }.toString() + edit.newText
    }
}
