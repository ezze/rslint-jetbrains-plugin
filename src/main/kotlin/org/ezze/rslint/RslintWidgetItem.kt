package org.ezze.rslint

import com.intellij.openapi.util.IconLoader
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.platform.lsp.api.LspClient
import com.intellij.platform.lsp.api.lsWidget.LspClientWidgetItem
import org.ezze.rslint.settings.RslintConfigurable

private val ICON = IconLoader.getIcon("/icons/rslint.svg", RslintWidgetItem::class.java)

class RslintWidgetItem(
    lspClient: LspClient,
    currentFile: VirtualFile?,
) : LspClientWidgetItem(lspClient, currentFile, ICON, RslintConfigurable::class.java) {
    private val descriptor: RslintLspClientDescriptor
        get() = lspClient.descriptor as RslintLspClientDescriptor

    override val isError: Boolean
        get() = super.isError || descriptor.configProblem != null

    override val statusBarTooltip: String
        get() = descriptor.configProblem ?: super.statusBarTooltip

    override val versionPostfix: String
        get() = descriptor.coreVersion?.let { " $it" } ?: ""
}
