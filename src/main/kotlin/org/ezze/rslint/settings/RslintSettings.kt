package org.ezze.rslint.settings

import com.intellij.openapi.components.BaseState
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.SimplePersistentStateComponent
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project

enum class RslintMode {
    DISABLED,
    AUTOMATIC,
    MANUAL,
}

const val DEFAULT_FILES_PATTERN = "**/*.{js,jsx,mjs,cjs,ts,tsx,mts,cts}"

@Service(Service.Level.PROJECT)
@State(name = "RslintSettings", storages = [Storage("rslint.xml")])
class RslintSettings : SimplePersistentStateComponent<RslintSettings.SettingsState>(SettingsState()) {
    class SettingsState : BaseState() {
        var mode by enum(RslintMode.AUTOMATIC)

        var nodeInterpreter by string()

        var rslintPackage by string()

        var useConfigFile by property(false)

        var configFile by string()

        var filesPattern by string(DEFAULT_FILES_PATTERN)

        var fixOnSave by property(false)
    }

    companion object {
        fun getInstance(project: Project): RslintSettings = project.service()
    }
}
