package org.ezze.rslint.fix

import com.intellij.ide.actionsOnSave.ActionOnSaveBackedByOwnConfigurable
import com.intellij.ide.actionsOnSave.ActionOnSaveComment
import com.intellij.ide.actionsOnSave.ActionOnSaveContext
import com.intellij.ide.actionsOnSave.ActionOnSaveInfo
import com.intellij.ide.actionsOnSave.ActionOnSaveInfoProvider
import org.ezze.rslint.settings.RslintConfigurable
import org.ezze.rslint.settings.RslintMode
import org.ezze.rslint.settings.RslintSettings

private const val ACTION_ON_SAVE_NAME = "Run rslint --fix"

private const val DISABLED_COMMENT = "Rslint is disabled"

class RslintActionOnSaveInfoProvider : ActionOnSaveInfoProvider() {
    override fun getActionOnSaveInfos(context: ActionOnSaveContext): Collection<ActionOnSaveInfo> {
        return listOf(RslintActionOnSaveInfo(context))
    }

    override fun getSearchableOptions(): Collection<String> = listOf(ACTION_ON_SAVE_NAME)
}

// The option is mirrored from the Rslint settings page, like ESLint does it.
private class RslintActionOnSaveInfo(context: ActionOnSaveContext) :
    ActionOnSaveBackedByOwnConfigurable<RslintConfigurable>(
        context,
        RslintConfigurable.ID,
        RslintConfigurable::class.java,
    ) {
    private val state = RslintSettings.getInstance(project).state

    override fun getActionOnSaveName(): String = ACTION_ON_SAVE_NAME

    override fun isApplicableAccordingToStoredState(): Boolean = state.mode != RslintMode.DISABLED

    override fun isApplicableAccordingToUiState(configurable: RslintConfigurable): Boolean {
        return configurable.selectedMode != RslintMode.DISABLED
    }

    override fun getCommentAccordingToStoredState(): ActionOnSaveComment? {
        return if (state.mode == RslintMode.DISABLED) ActionOnSaveComment.info(DISABLED_COMMENT) else null
    }

    override fun getCommentAccordingToUiState(configurable: RslintConfigurable): ActionOnSaveComment? {
        return if (configurable.selectedMode == RslintMode.DISABLED) ActionOnSaveComment.info(DISABLED_COMMENT) else null
    }

    override fun isActionOnSaveEnabledAccordingToStoredState(): Boolean = state.fixOnSave

    override fun isActionOnSaveEnabledAccordingToUiState(configurable: RslintConfigurable): Boolean {
        return configurable.fixOnSaveCheckBox.isSelected
    }

    override fun setActionOnSaveEnabled(configurable: RslintConfigurable, enabled: Boolean) {
        configurable.fixOnSaveCheckBox.isSelected = enabled
    }
}
