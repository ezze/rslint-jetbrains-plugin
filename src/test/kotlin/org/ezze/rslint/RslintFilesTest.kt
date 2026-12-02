package org.ezze.rslint

import org.ezze.rslint.settings.RslintMode

class RslintFilesTest : RslintTestCase() {
    fun `test automatic mode uses the closest config and core package from an ancestor`() {
        createFile("app/rslint.config.ts")
        createFile("node_modules/@rslint/core/package.json", "{}")
        val file = createFile("app/src/index.ts")

        val setup = resolveServerSetup(project, file)

        assertEquals(RslintServerSetup(directory("app"), directory("node_modules/@rslint/core"), null), setup)
    }

    fun `test automatic mode prefers the nested config`() {
        createFile("rslint.config.ts")
        createFile("packages/foo/rslint.config.mjs")
        createFile("node_modules/@rslint/core/package.json", "{}")
        val file = createFile("packages/foo/src/index.ts")

        assertEquals(directory("packages/foo"), resolveServerSetup(project, file)?.root)
    }

    fun `test automatic mode requires a config`() {
        createFile("node_modules/@rslint/core/package.json", "{}")

        assertNull(resolveServerSetup(project, createFile("src/index.ts")))
    }

    fun `test automatic mode requires the core package`() {
        createFile("rslint.config.ts")

        assertNull(resolveServerSetup(project, createFile("src/index.ts")))
    }

    fun `test disabled mode starts no server`() {
        createFile("rslint.config.ts")
        createFile("node_modules/@rslint/core/package.json", "{}")
        settings.mode = RslintMode.DISABLED

        assertNull(resolveServerSetup(project, createFile("src/index.ts")))
    }

    fun `test manual mode uses the selected package and config file`() {
        val configFile = createFile("configs/custom-lint.config.mjs")
        createFile("tools/rslint/package.json", "{}")
        settings.mode = RslintMode.MANUAL
        settings.rslintPackage = directory("tools/rslint").path
        settings.useConfigFile = true
        settings.configFile = configFile.path

        val setup = resolveServerSetup(project, createFile("configs/src/index.ts"))

        assertEquals(RslintServerSetup(directory("configs"), directory("tools/rslint"), configFile), setup)
    }

    fun `test manual mode searches the config when no file is selected`() {
        createFile("app/rslint.config.ts")
        createFile("tools/rslint/package.json", "{}")
        settings.mode = RslintMode.MANUAL
        settings.rslintPackage = directory("tools/rslint").path

        val setup = resolveServerSetup(project, createFile("app/src/index.ts"))

        assertEquals(RslintServerSetup(directory("app"), directory("tools/rslint"), null), setup)
    }

    fun `test manual mode requires the selected package`() {
        createFile("rslint.config.ts")
        createCorePackage("node_modules/@rslint/core")
        settings.mode = RslintMode.MANUAL

        assertNull(resolveServerSetup(project, createFile("src/index.ts")))

        settings.rslintPackage = "/missing/rslint"
        assertNull(resolveServerSetup(project, createFile("src/main.ts")))
    }

    fun `test manual mode requires the selected config file`() {
        settings.mode = RslintMode.MANUAL
        settings.rslintPackage = createCorePackage("tools/rslint").path
        settings.useConfigFile = true
        settings.configFile = "/missing/rslint.config.ts"

        assertNull(resolveServerSetup(project, createFile("src/index.ts")))
    }

    fun `test linted files match the files pattern outside node_modules`() {
        assertTrue(isLintedFile(project, createFile("src/index.tsx")))
        assertTrue(isLintedFile(project, createFile("index.mjs")))
        assertFalse(isLintedFile(project, createFile("src/index.less")))
        assertFalse(isLintedFile(project, createFile("node_modules/lib/index.js")))
    }

    fun `test files pattern is configurable`() {
        settings.filesPattern = "**/*.ts"

        assertTrue(isLintedFile(project, createFile("src/index.ts")))
        assertFalse(isLintedFile(project, createFile("src/index.tsx")))
    }

    fun `test config refresh reasons`() {
        assertEquals(ConfigRefreshReason.CONFIG_CHANGE, configRefreshReasonForFileName("rslint.config.ts"))
        assertEquals(ConfigRefreshReason.DEPENDENCY_CHANGE, configRefreshReasonForFileName("pnpm-lock.yaml"))
        assertNull(configRefreshReasonForFileName("eslint.config.ts"))
    }
}
