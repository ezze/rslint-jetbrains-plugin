package org.ezze.rslint

import com.intellij.lang.javascript.linter.GlobPatternUtil
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VirtualFile
import org.ezze.rslint.settings.DEFAULT_FILES_PATTERN
import org.ezze.rslint.settings.RslintMode
import org.ezze.rslint.settings.RslintSettings

private val CONFIG_FILE_NAMES: List<String> = listOf(
    "rslint.config.js",
    "rslint.config.mjs",
    "rslint.config.ts",
    "rslint.config.mts",
)

private val LOCKFILE_NAMES: List<String> = listOf(
    "package-lock.json",
    "pnpm-lock.yaml",
    "yarn.lock",
)

enum class ConfigRefreshReason(val value: String) {
    INITIAL("initial"),
    CONFIG_CHANGE("config-change"),
    DEPENDENCY_CHANGE("dependency-change"),
}

/**
 * Where an Rslint language server runs for a file: [root] is its working directory, [coreDirectory] is the
 * `@rslint/core` package and [configFile] is the explicitly selected config, if any.
 */
data class RslintServerSetup(
    val root: VirtualFile,
    val coreDirectory: VirtualFile,
    val configFile: VirtualFile?,
)

fun isLintedFile(project: Project, file: VirtualFile): Boolean {
    if (file.isDirectory || !file.isInLocalFileSystem || file.path.contains("/node_modules/")) {
        return false
    }
    val pattern = RslintSettings.getInstance(project).state.filesPattern ?: DEFAULT_FILES_PATTERN
    return GlobPatternUtil.isFileMatchingGlobPattern(project, pattern, file)
}

fun resolveServerSetup(project: Project, file: VirtualFile): RslintServerSetup? {
    val state = RslintSettings.getInstance(project).state
    return when (state.mode) {
        RslintMode.DISABLED -> null
        RslintMode.AUTOMATIC -> {
            val configDirectory = findConfigDirectory(file) ?: return null
            val coreDirectory = findCoreDirectory(configDirectory) ?: return null
            RslintServerSetup(configDirectory, coreDirectory, null)
        }
        RslintMode.MANUAL -> {
            val coreDirectory = state.rslintPackage?.let(LocalFileSystem.getInstance()::findFileByPath)
                ?: findConfigDirectory(file)?.let(::findCoreDirectory)
                ?: return null
            if (state.useConfigFile) {
                val configFile = state.configFile?.let(LocalFileSystem.getInstance()::findFileByPath) ?: return null
                RslintServerSetup(configFile.parent, coreDirectory, configFile)
            } else {
                RslintServerSetup(findConfigDirectory(file) ?: return null, coreDirectory, null)
            }
        }
    }
}

fun findConfigDirectory(file: VirtualFile): VirtualFile? {
    return generateSequence(file.parent) { it.parent }.firstOrNull { directory ->
        CONFIG_FILE_NAMES.any { directory.findChild(it) != null }
    }
}

fun findCoreDirectory(directory: VirtualFile): VirtualFile? {
    return generateSequence(directory) { it.parent }.firstNotNullOfOrNull {
        it.findFileByRelativePath("node_modules/@rslint/core/package.json")?.parent
    }
}

fun configRefreshReasonForFileName(fileName: String): ConfigRefreshReason? {
    return when (fileName) {
        in CONFIG_FILE_NAMES -> ConfigRefreshReason.CONFIG_CHANGE
        in LOCKFILE_NAMES -> ConfigRefreshReason.DEPENDENCY_CHANGE
        else -> null
    }
}
