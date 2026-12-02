package org.ezze.rslint

import java.util.concurrent.CompletableFuture
import org.eclipse.lsp4j.jsonrpc.services.JsonRequest
import org.eclipse.lsp4j.services.LanguageServer

data class ConfigRefreshParams(val reason: String)

interface RslintLanguageServer : LanguageServer {
    @JsonRequest("rslint/configRefresh")
    fun configRefresh(params: ConfigRefreshParams): CompletableFuture<Any?>
}
