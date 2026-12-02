package org.ezze.rslint.settings

import com.intellij.openapi.options.ConfigurationException
import com.intellij.openapi.util.Disposer
import org.ezze.rslint.RslintTestCase

class RslintConfigurableTest : RslintTestCase() {
    fun `test stored mode is shown`() {
        settings.mode = RslintMode.MANUAL
        val configurable = createConfigurable()

        assertEquals(RslintMode.MANUAL, configurable.selectedMode)
        assertFalse(configurable.isModified)
    }

    fun `test fix on save checkbox mirrored on the Actions on Save page is applied`() {
        val configurable = createConfigurable()

        configurable.fixOnSaveCheckBox.isSelected = true
        assertTrue(configurable.isModified)
        configurable.apply()

        assertTrue(settings.fixOnSave)
        assertFalse(configurable.isModified)
    }

    fun `test valid manual configuration is applied`() {
        setUpManualConfiguration()
        settings.useConfigFile = true
        settings.configFile = createFile("custom-lint.config.mjs").path
        val configurable = createConfigurable()

        configurable.fixOnSaveCheckBox.isSelected = true
        configurable.apply()

        assertTrue(settings.fixOnSave)
    }

    fun `test invalid rslint package is not applied`() {
        setUpManualConfiguration()
        settings.rslintPackage = directory("empty").path

        assertApplyFails(createConfigurable(), "No package is found")
    }

    fun `test invalid node interpreter is not applied`() {
        setUpManualConfiguration()
        settings.nodeInterpreter = "/missing/node"

        assertApplyFails(createConfigurable(), "")
    }

    fun `test missing config file is not applied`() {
        setUpManualConfiguration()
        settings.useConfigFile = true

        assertApplyFails(createConfigurable(), "Select a configuration file")
    }

    fun `test manual fields are not validated in automatic mode`() {
        settings.rslintPackage = "/missing/rslint"
        settings.useConfigFile = true
        val configurable = createConfigurable()

        configurable.fixOnSaveCheckBox.isSelected = true
        configurable.apply()

        assertTrue(settings.fixOnSave)
    }

    fun `test empty files pattern is not applied unless Rslint is disabled`() {
        settings.filesPattern = " "
        assertApplyFails(createConfigurable(), "Specify the files to lint")

        settings.mode = RslintMode.DISABLED
        val configurable = createConfigurable()
        configurable.fixOnSaveCheckBox.isSelected = true
        configurable.apply()
        assertTrue(settings.fixOnSave)
    }

    private fun setUpManualConfiguration() {
        settings.mode = RslintMode.MANUAL
        settings.nodeInterpreter = findNode().path
        settings.rslintPackage = createCorePackage("node_modules/@rslint/core").path
    }

    private fun assertApplyFails(configurable: RslintConfigurable, message: String) {
        configurable.fixOnSaveCheckBox.isSelected = true
        try {
            configurable.apply()
            fail("Invalid settings are applied")
        } catch (exception: ConfigurationException) {
            assertTrue(exception.localizedMessage, exception.localizedMessage.orEmpty().contains(message))
        }
        assertFalse(settings.fixOnSave)
    }

    private fun createConfigurable(): RslintConfigurable {
        val configurable = RslintConfigurable(project)
        configurable.createComponent()
        configurable.reset()
        Disposer.register(testRootDisposable) { configurable.disposeUIResources() }
        return configurable
    }
}
