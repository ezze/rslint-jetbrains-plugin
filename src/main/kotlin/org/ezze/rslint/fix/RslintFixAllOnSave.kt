package org.ezze.rslint.fix

import com.intellij.ide.actionsOnSave.impl.ActionsOnSaveFileDocumentManagerListener
import com.intellij.openapi.editor.Document
import com.intellij.openapi.project.Project
import org.ezze.rslint.settings.RslintMode
import org.ezze.rslint.settings.RslintSettings

class RslintFixAllOnSave : ActionsOnSaveFileDocumentManagerListener.DocumentUpdatingActionOnSave() {
    override val presentableName: String = "Rslint"

    override fun isEnabledForProject(project: Project): Boolean {
        val state = RslintSettings.getInstance(project).state
        return state.mode != RslintMode.DISABLED && state.fixOnSave
    }

    override suspend fun updateDocument(project: Project, document: Document) {
        fixAllRslintProblems(project, document)
    }
}
