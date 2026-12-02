package org.ezze.rslint.settings

import com.intellij.javascript.nodejs.interpreter.NodeJsInterpreterField
import com.intellij.javascript.nodejs.interpreter.NodeJsInterpreterRef
import com.intellij.javascript.nodejs.util.NodePackage
import com.intellij.javascript.nodejs.util.NodePackageField
import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.options.BoundSearchableConfigurable
import com.intellij.openapi.options.ConfigurationException
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogPanel
import com.intellij.platform.lsp.api.LspClientManager
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBRadioButton
import com.intellij.ui.dsl.builder.AlignX
import com.intellij.ui.dsl.builder.Cell
import com.intellij.ui.dsl.builder.MutableProperty
import com.intellij.ui.dsl.builder.bind
import com.intellij.ui.dsl.builder.bindSelected
import com.intellij.ui.dsl.builder.bindText
import com.intellij.ui.dsl.builder.panel
import com.intellij.ui.dsl.builder.selected
import com.intellij.ui.layout.not
import org.ezze.rslint.RslintLspIntegrationProvider

class RslintConfigurable(private val project: Project) : BoundSearchableConfigurable("Rslint", ID, ID) {
    private lateinit var disabledRadioButton: JBRadioButton

    private lateinit var manualRadioButton: JBRadioButton

    private lateinit var configFileRadioButton: JBRadioButton

    private lateinit var dialogPanel: DialogPanel

    lateinit var fixOnSaveCheckBox: JBCheckBox
        private set

    val selectedMode: RslintMode
        get() = when {
            disabledRadioButton.isSelected -> RslintMode.DISABLED
            manualRadioButton.isSelected -> RslintMode.MANUAL
            else -> RslintMode.AUTOMATIC
        }

    override fun createPanel(): DialogPanel {
        val state = RslintSettings.getInstance(project).state
        val interpreterField = NodeJsInterpreterField(project, false)
        val packageField = NodePackageField(interpreterField, RSLINT_PACKAGE_NAME)
        dialogPanel = panel {
            lateinit var disabledRadioCell: Cell<JBRadioButton>
            lateinit var manualRadioCell: Cell<JBRadioButton>
            buttonsGroup {
                row {
                    disabledRadioCell = radioButton("Disable Rslint", RslintMode.DISABLED)
                }
                row {
                    radioButton("Automatic Rslint configuration", RslintMode.AUTOMATIC)
                        .comment(
                            "Rslint runs for files having an rslint.config.* file above them, " +
                                "using @rslint/core from the closest node_modules and the project Node.js interpreter.",
                        )
                }
                row {
                    manualRadioCell = radioButton("Manual Rslint configuration", RslintMode.MANUAL)
                }
            }.bind(state::mode)
            disabledRadioButton = disabledRadioCell.component
            manualRadioButton = manualRadioCell.component
            indent {
                row("Node interpreter:") {
                    cell(interpreterField)
                        .align(AlignX.FILL)
                        .bind(
                            { it.interpreterRef },
                            { field, ref -> field.interpreterRef = ref },
                            MutableProperty(
                                { state.nodeInterpreter?.let(NodeJsInterpreterRef::create) ?: NodeJsInterpreterRef.createProjectRef() },
                                { state.nodeInterpreter = it.referenceName.takeUnless { _ -> it.isProjectRef } },
                            ),
                        )
                        .validationOnApply { field ->
                            manualError { validateNodeInterpreter(project, field.interpreter) }?.let(::error)
                        }
                }
                row("Rslint package:") {
                    cell(packageField)
                        .align(AlignX.FILL)
                        .bind(
                            { it.selected },
                            { field, nodePackage -> field.selected = nodePackage },
                            MutableProperty(
                                { NodePackage(state.rslintPackage.orEmpty()) },
                                { state.rslintPackage = it.systemIndependentPath.ifEmpty { null } },
                            ),
                        )
                        .validationOnApply { field ->
                            manualError { validateRslintPackage(field.selected.systemDependentPath) }?.let(::error)
                        }
                }
                buttonsGroup("Configuration file:") {
                    row {
                        radioButton("Automatic search", false)
                    }
                    row {
                        val configFileRadioCell = radioButton("", true)
                        configFileRadioButton = configFileRadioCell.component
                        textFieldWithBrowseButton(
                            FileChooserDescriptorFactory.singleFile().withTitle("Select Rslint Configuration File"),
                            project,
                        )
                            .align(AlignX.FILL)
                            .bindText({ state.configFile.orEmpty() }, { state.configFile = it.ifEmpty { null } })
                            .enabledIf(configFileRadioCell.selected)
                            .validationOnApply { field ->
                                manualError {
                                    validateConfigFile(field.text).takeIf { configFileRadioButton.isSelected }
                                }?.let(::error)
                            }
                    }
                }.bind(state::useConfigFile)
            }.visibleIf(manualRadioCell.selected)
            row("Run for files:") {
                textField()
                    .align(AlignX.FILL)
                    .bindText({ state.filesPattern ?: DEFAULT_FILES_PATTERN }, { state.filesPattern = it })
                    .comment("Glob pattern of the files to lint, relative to the project root")
                    .validationOnApply { field ->
                        validateFilesPattern(field.text).takeUnless { disabledRadioButton.isSelected }?.let(::error)
                    }
            }.enabledIf(disabledRadioCell.selected.not())
            row {
                fixOnSaveCheckBox = checkBox("Run rslint --fix on save")
                    .bindSelected(state::fixOnSave)
                    .component
            }.enabledIf(disabledRadioCell.selected.not())
        }
        return dialogPanel
    }

    // Validation errors are shown under the fields and keep invalid settings from being applied.
    override fun apply() {
        dialogPanel.validateAll().firstOrNull()?.let { throw ConfigurationException(it.message) }
        super.apply()
        LspClientManager.getInstance(project).stopAndRestartClientsIfNeeded(RslintLspIntegrationProvider::class.java)
    }

    private fun manualError(validate: () -> String?): String? {
        return if (manualRadioButton.isSelected) validate() else null
    }

    companion object {
        const val ID = "settings.javascript.linters.rslint"

        const val RSLINT_PACKAGE_NAME = "@rslint/core"
    }
}
