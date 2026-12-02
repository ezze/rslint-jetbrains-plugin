package org.ezze.rslint.fix

import org.ezze.rslint.RslintTestCase

class RslintFixAllActionTest : RslintTestCase() {
    fun `test action is hidden without a running Rslint server`() {
        myFixture.configureFromExistingVirtualFile(createFile("src/index.ts", "const value = 1;\n"))

        val presentation = myFixture.testAction(RslintFixAllAction())

        assertFalse(presentation.isEnabledAndVisible)
    }
}
