package org.ezze.rslint.fix

import org.ezze.rslint.RslintTestCase
import org.ezze.rslint.settings.RslintMode

class RslintFixAllOnSaveTest : RslintTestCase() {
    fun `test fix on save runs only when enabled`() {
        val actionOnSave = RslintFixAllOnSave()
        assertFalse(actionOnSave.isEnabledForProject(project))

        settings.fixOnSave = true
        assertTrue(actionOnSave.isEnabledForProject(project))

        settings.mode = RslintMode.DISABLED
        assertFalse(actionOnSave.isEnabledForProject(project))
    }
}
