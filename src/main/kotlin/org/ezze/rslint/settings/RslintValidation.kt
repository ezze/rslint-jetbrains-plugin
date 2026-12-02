package org.ezze.rslint.settings

import com.google.gson.JsonParser
import com.intellij.javascript.nodejs.interpreter.NodeJsInterpreter
import com.intellij.javascript.nodejs.interpreter.local.NodeJsLocalInterpreter
import com.intellij.openapi.project.Project
import java.nio.file.Files
import java.nio.file.InvalidPathException
import java.nio.file.Path

private val CONFIG_FILE_EXTENSIONS: Set<String> = setOf("js", "mjs", "cjs", "ts", "mts", "cts")

/** Validation of the manual configuration fields: each function returns an error message or `null`. */
internal fun validateNodeInterpreter(project: Project, interpreter: NodeJsInterpreter?): String? {
    return when (interpreter) {
        null -> "Select a Node.js interpreter"
        !is NodeJsLocalInterpreter -> "Only local Node.js interpreters are supported"
        else -> interpreter.validate(project)
    }
}

internal fun validateRslintPackage(path: String): String? {
    if (path.isBlank()) {
        return "Select the ${RslintConfigurable.RSLINT_PACKAGE_NAME} package"
    }
    val packageJson = toPath(path)?.resolve("package.json")
    if (packageJson == null || !Files.isRegularFile(packageJson)) {
        return "No package is found in $path"
    }
    val name = runCatching {
        JsonParser.parseString(Files.readString(packageJson)).asJsonObject.get("name")?.asString
    }.getOrNull()
    if (name != RslintConfigurable.RSLINT_PACKAGE_NAME) {
        return "$path is not the ${RslintConfigurable.RSLINT_PACKAGE_NAME} package"
    }
    return null
}

internal fun validateConfigFile(path: String): String? {
    if (path.isBlank()) {
        return "Select a configuration file"
    }
    val file = toPath(path)
    if (file == null || !Files.isRegularFile(file)) {
        return "Configuration file $path is not found"
    }
    if (file.fileName.toString().substringAfterLast('.', "") !in CONFIG_FILE_EXTENSIONS) {
        return "Configuration file must be a JavaScript or TypeScript module"
    }
    return null
}

internal fun validateFilesPattern(pattern: String): String? {
    return if (pattern.isBlank()) "Specify the files to lint" else null
}

private fun toPath(path: String): Path? {
    return try {
        Path.of(path)
    } catch (_: InvalidPathException) {
        null
    }
}
