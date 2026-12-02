package org.ezze.rslint

import com.intellij.openapi.application.runWriteAction
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.platform.lsp.api.LspClient
import com.intellij.platform.lsp.api.LspClientManager
import com.intellij.testFramework.PlatformTestUtil
import java.io.File
import kotlinx.coroutines.launch
import org.eclipse.lsp4j.CodeActionContext
import org.eclipse.lsp4j.CodeActionParams
import org.eclipse.lsp4j.Position
import org.eclipse.lsp4j.Range
import org.ezze.rslint.fix.RslintFixAllAction
import org.ezze.rslint.fix.RslintFixAllOnSave
import org.ezze.rslint.fix.fixAllRslintProblems
import org.ezze.rslint.settings.RslintMode

/**
 * Runs the bundled worker with the `@rslint/core` package pinned in `worker/package.json` through the IDE LSP client.
 */
class RslintIntegrationTest : RslintTestCase() {
    override fun setUp() {
        super.setUp()
        settings.mode = RslintMode.MANUAL
        settings.nodeInterpreter = findNode().path
        settings.rslintPackage = File("worker/node_modules/@rslint/core").absolutePath
    }

    override fun tearDown() {
        try {
            LspClientManager.getInstance(project).stopClients(RslintLspIntegrationProvider::class.java)
        } finally {
            super.tearDown()
        }
    }

    fun `test problems are highlighted and fixed`() {
        createFile("app/rslint.config.mjs", "export default [{ rules: { 'no-var': 'error' } }];\n")
        val file = createFile("app/src/probe.js", "var value = 1;\nexport { value };\n")
        myFixture.configureFromExistingVirtualFile(file)

        val client = waitFor("Rslint server to start") { RslintProjectService.getInstance(project).findRunningClient(file) }
        val highlight = waitFor("Rslint diagnostics") {
            myFixture.doHighlighting().firstOrNull { it.description.orEmpty().startsWith("Rslint:") }
        }
        assertEquals("Rslint: Unexpected var, use let or const instead. (no-var)", highlight.description)
        assertWidget(client, file.parent.parent)

        val document = FileDocumentManager.getInstance().getDocument(file)!!
        RslintProjectService.getInstance(project).coroutineScope.launch { fixAllRslintProblems(project, document) }
        waitFor("problems to be fixed") { document.text.takeIf { it.startsWith("let value") } }
    }

    fun `test Fix Rslint Problems action fixes the file`() {
        createFile("app/rslint.config.mjs", "export default [{ rules: { 'no-var': 'error' } }];\n")
        val file = createFile("app/src/probe.js", "var value = 1;\nexport { value };\n")
        myFixture.configureFromExistingVirtualFile(file)
        waitForHighlight()

        val presentation = myFixture.testAction(RslintFixAllAction())

        assertTrue(presentation.isEnabledAndVisible)
        waitFor("problems to be fixed") { myFixture.editor.document.text.takeIf { it.startsWith("let value") } }
    }

    fun `test fix on save fixes the file`() {
        createFile("app/rslint.config.mjs", "export default [{ rules: { 'no-var': 'error' } }];\n")
        val file = createFile("app/src/probe.js", "var value = 1;\nexport { value };\n")
        myFixture.configureFromExistingVirtualFile(file)
        waitForHighlight()
        val document = myFixture.editor.document

        RslintProjectService.getInstance(project).coroutineScope.launch { RslintFixAllOnSave().updateDocument(project, document) }

        waitFor("problems to be fixed") { document.text.takeIf { it.startsWith("let value") } }
    }

    fun `test fixing a file without problems keeps it`() {
        createFile("app/rslint.config.mjs", "export default [{ rules: { 'no-var': 'error' } }];\n")
        val file = createFile("app/src/probe.js", "const value = 1;\nexport { value };\n")
        myFixture.configureFromExistingVirtualFile(file)
        waitFor("Rslint server to start") { RslintProjectService.getInstance(project).findRunningClient(file) }
        val document = myFixture.editor.document
        var finished = false

        RslintProjectService.getInstance(project).coroutineScope.launch {
            fixAllRslintProblems(project, document)
            finished = true
        }

        waitFor("fixing to finish") { true.takeIf { finished } }
        assertEquals("const value = 1;\nexport { value };\n", document.text)
    }

    fun `test disable comment gets the indentation of the line`() {
        createFile("app/rslint.config.mjs", "export default [{ rules: { 'no-var': 'error' } }];\n")
        val file = createFile("app/src/probe.js", "export function probe() {\n  var value = 1;\n  return value;\n}\n")
        myFixture.configureFromExistingVirtualFile(file)
        waitForHighlight()
        val client = RslintProjectService.getInstance(project).findRunningClient(file)!!
        val params = CodeActionParams(
            client.getDocumentIdentifier(file),
            Range(Position(1, 0), Position(1, 16)),
            CodeActionContext(emptyList()),
        )

        val disableAction = client.sendRequestSync(TIMEOUT_MS.toInt()) { it.textDocumentService.codeAction(params) }
            .orEmpty()
            .mapNotNull { it.right }
            .first { it.title == "Disable no-var for this line" }
        // Quick fixes and intentions share the code action, which must not be indented twice.
        RslintCodeActionsSupport().createQuickFix(client, disableAction)
        RslintCodeActionsSupport().createIntentionAction(client, disableAction)

        val edit = disableAction.edit.changes.values.single().single()
        assertEquals("  // rslint-disable-next-line no-var\n", edit.newText)
    }

    fun `test config changes are applied`() {
        val config = createFile("app/rslint.config.mjs", "export default [{ rules: { 'no-var': 'error' } }];\n")
        val file = createFile("app/src/probe.js", "var value = 1;\nexport { value };\n")
        myFixture.configureFromExistingVirtualFile(file)
        waitForHighlight()

        runWriteAction { VfsUtil.saveText(config, "export default [{ rules: { 'no-var': 'off' } }];\n") }

        waitFor("disabled rule to disappear") { true.takeIf { rslintHighlights().isEmpty() } }
    }

    fun `test config errors are shown in the widget`() {
        createFile("app/rslint.config.mjs", "throw new Error('Broken config');\n")
        val file = createFile("app/src/probe.js", "var value = 1;\nexport { value };\n")
        myFixture.configureFromExistingVirtualFile(file)

        val client = waitFor("Rslint server to start") { RslintProjectService.getInstance(project).findRunningClient(file) }
        val descriptor = client.descriptor as RslintLspClientDescriptor
        val problem = waitFor("config problem") { descriptor.configProblem }

        assertTrue(problem, problem.contains("Broken config"))
        assertTrue(RslintWidgetItem(client, file).isError)
    }

    private fun rslintHighlights() = myFixture.doHighlighting().filter { it.description.orEmpty().startsWith("Rslint:") }

    private fun waitForHighlight() = waitFor("Rslint diagnostics") { rslintHighlights().firstOrNull() }

    private fun assertWidget(client: LspClient, root: VirtualFile) {
        val widgetItem = RslintWidgetItem(client, root.findFileByRelativePath("src/probe.js"))
        assertFalse(widgetItem.isError)
        assertEquals("0.10.1", (client.descriptor as RslintLspClientDescriptor).coreVersion)
    }

    private fun <T : Any> waitFor(what: String, value: () -> T?): T {
        val deadline = System.currentTimeMillis() + TIMEOUT_MS
        while (System.currentTimeMillis() < deadline) {
            PlatformTestUtil.dispatchAllEventsInIdeEventQueue()
            value()?.let { return it }
            Thread.sleep(POLL_MS)
        }
        fail("Timed out waiting for $what")
        error("unreachable")
    }

    private companion object {
        const val TIMEOUT_MS = 60_000L

        const val POLL_MS = 100L
    }
}
