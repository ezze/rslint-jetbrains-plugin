package org.ezze.rslint

import com.intellij.openapi.vfs.VirtualFile
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.testFramework.fixtures.TempDirTestFixture
import com.intellij.testFramework.fixtures.impl.TempDirTestFixtureImpl
import org.ezze.rslint.settings.RslintSettings

/**
 * Base test case keeping files in a real local directory, since the plugin lints local files only, and resetting
 * the project settings shared by light tests.
 */
abstract class RslintTestCase : BasePlatformTestCase() {
    override fun createTempDirTestFixture(): TempDirTestFixture = TempDirTestFixtureImpl()

    override fun setUp() {
        super.setUp()
        RslintSettings.getInstance(project).loadState(RslintSettings.SettingsState())
    }

    protected val settings: RslintSettings.SettingsState
        get() = RslintSettings.getInstance(project).state

    protected fun createFile(path: String, text: String = ""): VirtualFile = myFixture.tempDirFixture.createFile(path, text)

    protected fun directory(path: String): VirtualFile = myFixture.tempDirFixture.findOrCreateDir(path)
}
