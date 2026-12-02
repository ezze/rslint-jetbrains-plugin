package org.ezze.rslint

import com.google.gson.JsonObject
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.platform.lsp.api.Lsp4jClient
import com.intellij.platform.lsp.api.LspServerNotificationsHandler
import org.eclipse.lsp4j.jsonrpc.services.JsonNotification

class RslintLsp4jClient(
    handler: LspServerNotificationsHandler,
    private val descriptor: RslintLspClientDescriptor,
) : Lsp4jClient(handler) {
    @JsonNotification("rstack/rslintConfigDependency")
    fun configDependencyStatus(status: JsonObject) {
        val problem = describeConfigProblem(status)
        if (problem != null && problem != descriptor.configProblem) {
            NotificationGroupManager.getInstance()
                .getNotificationGroup("Rslint")
                .createNotification("Rslint", problem, NotificationType.WARNING)
                .notify(descriptor.project)
        }
        descriptor.configProblem = problem
    }
}

/** Describes a config problem reported by the lint worker, or returns `null` when the config is fine. */
internal fun describeConfigProblem(status: JsonObject): String? {
    return when (status.get("kind")?.asString) {
        "missing" -> {
            val failure = status.getAsJsonObject("failure")
            "Cannot load ${failure.get("configPath").asString}: ${failure.get("cause").asString}. " +
                "Install the project dependencies to enable Rslint for this config."
        }
        "plugin" -> "Rslint ESLint plugin host failed: ${status.get("cause").asString}"
        "error" -> "Rslint config error: ${status.get("message").asString}"
        else -> null
    }
}
