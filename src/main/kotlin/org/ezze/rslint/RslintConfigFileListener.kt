package org.ezze.rslint

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.newvfs.BulkFileListener
import com.intellij.openapi.vfs.newvfs.events.VFileEvent
import org.ezze.rslint.settings.RslintSettings

class RslintConfigFileListener(private val project: Project) : BulkFileListener {
    override fun after(events: List<VFileEvent>) {
        val configFile = RslintSettings.getInstance(project).state.configFile
        val reason = events.asSequence()
            .mapNotNull {
                if (it.path == configFile) {
                    ConfigRefreshReason.CONFIG_CHANGE
                } else {
                    configRefreshReasonForFileName(it.path.substringAfterLast('/'))
                }
            }
            .lastOrNull()
            ?: return
        val service = RslintProjectService.getInstance(project)
        if (service.clients().isNotEmpty()) {
            service.scheduleConfigRefresh(reason)
        }
    }
}
