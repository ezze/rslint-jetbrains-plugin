package org.ezze.rslint

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.platform.lsp.api.LspClient
import com.intellij.platform.lsp.api.LspIntegrationProvider
import com.intellij.platform.lsp.api.lsWidget.LspClientWidgetItem

class RslintLspIntegrationProvider : LspIntegrationProvider {
    override fun fileOpened(
        project: Project,
        file: VirtualFile,
        clientStarter: LspIntegrationProvider.LspClientStarter,
    ) {
        if (!isLintedFile(project, file)) {
            return
        }
        val setup = resolveServerSetup(project, file) ?: return
        clientStarter.ensureClientStarted(RslintLspClientDescriptor(project, setup))
    }

    override fun createWidgetItem(lspClient: LspClient, currentFile: VirtualFile?): LspClientWidgetItem {
        return RslintWidgetItem(lspClient, currentFile)
    }
}
