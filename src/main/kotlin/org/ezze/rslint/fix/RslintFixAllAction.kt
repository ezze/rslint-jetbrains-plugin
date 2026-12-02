package org.ezze.rslint.fix

import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import kotlinx.coroutines.launch
import org.ezze.rslint.RslintProjectService

class RslintFixAllAction : AnAction() {
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun update(event: AnActionEvent) {
        val project = event.project
        val file = event.getData(CommonDataKeys.VIRTUAL_FILE)
        event.presentation.isEnabledAndVisible =
            project != null &&
            file != null &&
            event.getData(CommonDataKeys.EDITOR) != null &&
            RslintProjectService.getInstance(project).findRunningClient(file) != null
    }

    override fun actionPerformed(event: AnActionEvent) {
        val project = event.project ?: return
        val document = event.getData(CommonDataKeys.EDITOR)?.document ?: return
        RslintProjectService.getInstance(project).coroutineScope.launch {
            fixAllRslintProblems(project, document)
        }
    }
}
