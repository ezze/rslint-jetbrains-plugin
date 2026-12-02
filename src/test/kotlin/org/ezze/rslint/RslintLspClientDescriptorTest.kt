package org.ezze.rslint

import java.io.File
import org.ezze.rslint.settings.RslintMode

class RslintLspClientDescriptorTest : RslintTestCase() {
    fun `test worker command line passes the core package and the selected config`() {
        val node = System.getenv("PATH").split(File.pathSeparator)
            .map { File(it, "node") }
            .firstOrNull { it.canExecute() }
            ?: error("Node.js is required for tests")
        val configFile = createFile("app/custom-lint.config.mjs")
        val coreDirectory = directory("tools/rslint")
        settings.mode = RslintMode.MANUAL
        settings.nodeInterpreter = node.path
        val descriptor = RslintLspClientDescriptor(project, RslintServerSetup(directory("app"), coreDirectory, configFile))

        val commandLine = descriptor.createCommandLine()

        assertEquals(node.path, commandLine.exePath)
        assertTrue(commandLine.parametersList[0].endsWith("worker/lint-worker.cjs"))
        assertEquals(
            listOf("--lsp", "--core", coreDirectory.path, "--config", configFile.path),
            commandLine.parametersList.list.drop(1),
        )
        assertEquals(directory("app").toNioPath(), commandLine.workingDirectory)
    }

    fun `test files are served by the server of their config`() {
        createFile("app/rslint.config.ts")
        createFile("app/nested/rslint.config.ts")
        val coreDirectory = createFile("node_modules/@rslint/core/package.json", "{}").parent
        val descriptor = RslintLspClientDescriptor(project, RslintServerSetup(directory("app"), coreDirectory, null))

        assertTrue(descriptor.isSupportedFile(createFile("app/src/index.ts")))
        assertFalse(descriptor.isSupportedFile(createFile("app/nested/index.ts")))
        assertFalse(descriptor.isSupportedFile(createFile("app/src/styles.less")))
    }

    fun `test core version is read from the package`() {
        val coreDirectory = createFile("node_modules/@rslint/core/package.json", """{ "version": "0.10.1" }""").parent
        val descriptor = RslintLspClientDescriptor(project, RslintServerSetup(directory("app"), coreDirectory, null))

        assertEquals("0.10.1", descriptor.coreVersion)
    }
}
