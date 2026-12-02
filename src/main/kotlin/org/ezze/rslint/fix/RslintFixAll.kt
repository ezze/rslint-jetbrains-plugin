package org.ezze.rslint.fix

import com.intellij.openapi.command.writeCommandAction
import com.intellij.openapi.editor.Document
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.project.Project
import org.eclipse.lsp4j.CodeActionContext
import org.eclipse.lsp4j.CodeActionParams
import org.eclipse.lsp4j.Position
import org.eclipse.lsp4j.Range
import org.eclipse.lsp4j.TextEdit
import org.ezze.rslint.RslintProjectService

private const val FIX_ALL_KIND = "source.fixAll.rslint"

suspend fun fixAllRslintProblems(project: Project, document: Document) {
    val file = FileDocumentManager.getInstance().getFile(document) ?: return
    val client = RslintProjectService.getInstance(project).findRunningClient(file) ?: return
    val modificationStamp = document.modificationStamp
    val params = CodeActionParams(
        client.getDocumentIdentifier(file),
        Range(Position(0, 0), documentEnd(document)),
        CodeActionContext(emptyList(), listOf(FIX_ALL_KIND)),
    )
    val actions = client.sendRequest { it.textDocumentService.codeAction(params) } ?: return
    val edits = actions
        .mapNotNull { it.right?.edit?.changes }
        .flatMap { changes -> changes.filterKeys { client.descriptor.findFileByUri(it) == file }.values.flatten() }
    if (edits.isEmpty()) {
        return
    }
    writeCommandAction(project, "Fix Rslint Problems") {
        if (document.modificationStamp == modificationStamp) {
            applyTextEdits(document, edits)
        }
    }
}

private fun documentEnd(document: Document): Position {
    val line = maxOf(document.lineCount - 1, 0)
    return Position(line, document.getLineEndOffset(line) - document.getLineStartOffset(line))
}

internal fun applyTextEdits(document: Document, edits: List<TextEdit>) {
    val ranges = edits
        .map { Triple(offset(document, it.range.start), offset(document, it.range.end), it.newText) }
        .sortedByDescending { it.first }
    for ((start, end, text) in ranges) {
        document.replaceString(start, end, text)
    }
}

// LSP positions use UTF-16 code units, just like Java strings.
private fun offset(document: Document, position: Position): Int {
    if (position.line >= document.lineCount) {
        return document.textLength
    }
    val lineStart = document.getLineStartOffset(position.line)
    return minOf(lineStart + position.character, document.getLineEndOffset(position.line))
}
