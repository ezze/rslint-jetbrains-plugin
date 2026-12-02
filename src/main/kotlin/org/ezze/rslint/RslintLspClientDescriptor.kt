package org.ezze.rslint

import com.google.gson.JsonParser
import com.intellij.execution.ExecutionException
import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.ide.plugins.PluginManagerCore
import com.intellij.javascript.nodejs.interpreter.NodeJsInterpreterRef
import com.intellij.openapi.extensions.PluginId
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.platform.lsp.api.Lsp4jClient
import com.intellij.platform.lsp.api.LspClientDescriptor
import com.intellij.platform.lsp.api.LspServerListener
import com.intellij.platform.lsp.api.LspServerNotificationsHandler
import com.intellij.platform.lsp.api.customization.LspCodeActionsCustomizer
import com.intellij.platform.lsp.api.customization.LspCustomization
import com.intellij.platform.lsp.api.customization.LspDiagnosticsCustomizer
import java.nio.charset.StandardCharsets
import java.nio.file.Path
import org.eclipse.lsp4j.InitializeResult
import org.eclipse.lsp4j.services.LanguageServer
import org.ezze.rslint.settings.RslintMode
import org.ezze.rslint.settings.RslintSettings

class RslintLspClientDescriptor(
    project: Project,
    private val setup: RslintServerSetup,
) : LspClientDescriptor(project, "Rslint", setup.root) {
    @Volatile
    var configProblem: String? = null

    val coreVersion: String? by lazy {
        val packageJson = setup.coreDirectory.findChild("package.json") ?: return@lazy null
        runCatching {
            JsonParser.parseString(VfsUtilCore.loadText(packageJson)).asJsonObject.get("version")?.asString
        }.getOrNull()
    }

    override fun isSupportedFile(file: VirtualFile): Boolean {
        return isLintedFile(project, file) && resolveServerSetup(project, file) == setup
    }

    override fun createCommandLine(): GeneralCommandLine {
        val state = RslintSettings.getInstance(project).state
        val interpreterRef = state.nodeInterpreter
            ?.takeIf { state.mode == RslintMode.MANUAL }
            ?.let(NodeJsInterpreterRef::create)
            ?: NodeJsInterpreterRef.createProjectRef()
        val interpreter = interpreterRef.resolveAsLocal(project)
        val configArguments = setup.configFile?.let { listOf("--config", it.path) } ?: emptyList()
        return GeneralCommandLine(
            listOf(
                interpreter.interpreterSystemDependentPath,
                workerPath().toString(),
                "--lsp",
                "--core",
                setup.coreDirectory.path,
            ) + configArguments,
        )
            .withWorkingDirectory(setup.root.toNioPath())
            .withCharset(StandardCharsets.UTF_8)
    }

    override val lspCustomization: LspCustomization = object : LspCustomization() {
        override val diagnosticsCustomizer: LspDiagnosticsCustomizer = RslintDiagnosticsSupport()

        override val codeActionsCustomizer: LspCodeActionsCustomizer = RslintCodeActionsSupport()
    }

    override val lsp4jServerClass: Class<out LanguageServer> = RslintLanguageServer::class.java

    override fun createLsp4jClient(handler: LspServerNotificationsHandler): Lsp4jClient {
        return RslintLsp4jClient(handler, this)
    }

    override val lspServerListener: LspServerListener = object : LspServerListener {
        override fun serverInitialized(params: InitializeResult) {
            RslintProjectService.getInstance(project).refreshInitialConfig(this@RslintLspClientDescriptor)
        }
    }

    private fun workerPath(): Path {
        val plugin = PluginManagerCore.getPlugin(PluginId.getId(PLUGIN_ID))
            ?: throw ExecutionException("Rslint plugin descriptor is not found")
        return plugin.pluginPath.resolve("worker/lint-worker.cjs")
    }

    private companion object {
        const val PLUGIN_ID = "org.ezze.rslint"
    }
}
