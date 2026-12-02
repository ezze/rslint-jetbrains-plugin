package org.ezze.rslint

import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.platform.lsp.api.LspClient
import com.intellij.platform.lsp.api.LspClientManager
import com.intellij.platform.lsp.api.LspServerState
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Service(Service.Level.PROJECT)
class RslintProjectService(
    private val project: Project,
    val coroutineScope: CoroutineScope,
) {
    private var pendingConfigRefresh: Job? = null

    fun clients(): Collection<LspClient> {
        return LspClientManager.getInstance(project).getClients(RslintLspIntegrationProvider::class.java)
    }

    fun findRunningClient(file: VirtualFile): LspClient? {
        return clients().firstOrNull { it.state == LspServerState.Running && it.descriptor.isSupportedFile(file) }
    }

    fun refreshInitialConfig(descriptor: RslintLspClientDescriptor) {
        coroutineScope.launch {
            val client = clients().firstOrNull { it.descriptor === descriptor } ?: return@launch
            // The listener fires before the client is marked as running.
            while (client.state == LspServerState.Initializing) {
                delay(INITIALIZATION_POLL_MS)
            }
            if (client.state == LspServerState.Running) {
                refreshConfig(client, ConfigRefreshReason.INITIAL)
            }
        }
    }

    @Synchronized
    fun scheduleConfigRefresh(reason: ConfigRefreshReason) {
        pendingConfigRefresh?.cancel()
        pendingConfigRefresh = coroutineScope.launch {
            delay(CONFIG_REFRESH_DEBOUNCE_MS)
            for (client in clients().filter { it.state == LspServerState.Running }) {
                refreshConfig(client, reason)
            }
        }
    }

    private suspend fun refreshConfig(client: LspClient, reason: ConfigRefreshReason) {
        try {
            client.sendRequest { (it as RslintLanguageServer).configRefresh(ConfigRefreshParams(reason.value)) }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            LOG.warn("Rslint config refresh (${reason.value}) failed", exception)
        }
    }

    companion object {
        private val LOG = logger<RslintProjectService>()

        private const val INITIALIZATION_POLL_MS = 50L

        private const val CONFIG_REFRESH_DEBOUNCE_MS = 300L

        fun getInstance(project: Project): RslintProjectService = project.service()
    }
}
