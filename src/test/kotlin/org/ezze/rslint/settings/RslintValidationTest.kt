package org.ezze.rslint.settings

import com.intellij.javascript.nodejs.interpreter.local.NodeJsLocalInterpreter
import org.ezze.rslint.RslintTestCase

class RslintValidationTest : RslintTestCase() {
    fun `test node interpreter must be selected and local`() {
        assertEquals("Select a Node.js interpreter", validateNodeInterpreter(project, null))
        assertNotNull(validateNodeInterpreter(project, NodeJsLocalInterpreter("/missing/node")))
        assertNull(validateNodeInterpreter(project, NodeJsLocalInterpreter(findNode().path)))
    }

    fun `test rslint package must be selected`() {
        assertEquals("Select the @rslint/core package", validateRslintPackage(" "))
    }

    fun `test rslint package must exist`() {
        assertEquals("No package is found in /missing/rslint", validateRslintPackage("/missing/rslint"))
        val directory = directory("empty").path
        assertEquals("No package is found in $directory", validateRslintPackage(directory))
    }

    fun `test rslint package must be rslint core`() {
        val otherPackage = createFile("eslint/package.json", """{ "name": "eslint" }""").parent.path
        val brokenPackage = createFile("broken/package.json", "{").parent.path

        assertEquals("$otherPackage is not the @rslint/core package", validateRslintPackage(otherPackage))
        assertEquals("$brokenPackage is not the @rslint/core package", validateRslintPackage(brokenPackage))
        assertNull(validateRslintPackage(createCorePackage("node_modules/@rslint/core").path))
    }

    fun `test config file must be an existing module`() {
        assertEquals("Select a configuration file", validateConfigFile(""))
        assertEquals("Configuration file /missing/rslint.config.ts is not found", validateConfigFile("/missing/rslint.config.ts"))
        val directory = directory("rslint.config.ts").path
        assertEquals("Configuration file $directory is not found", validateConfigFile(directory))
        assertEquals(
            "Configuration file must be a JavaScript or TypeScript module",
            validateConfigFile(createFile("rslint.json", "{}").path),
        )
        assertNull(validateConfigFile(createFile("custom-lint.config.mts").path))
    }

    fun `test files pattern must not be empty`() {
        assertEquals("Specify the files to lint", validateFilesPattern(" "))
        assertNull(validateFilesPattern(DEFAULT_FILES_PATTERN))
    }
}
