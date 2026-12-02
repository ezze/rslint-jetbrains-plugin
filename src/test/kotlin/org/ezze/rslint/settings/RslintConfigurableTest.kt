package org.ezze.rslint.settings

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

    private fun createConfigurable(): RslintConfigurable {
        val configurable = RslintConfigurable(project)
        configurable.createComponent()
        configurable.reset()
        Disposer.register(testRootDisposable) { configurable.disposeUIResources() }
        return configurable
    }
}
