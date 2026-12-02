package org.ezze.rslint

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import junit.framework.TestCase

class RslintConfigProblemTest : TestCase() {
    fun `test fine configs have no problem`() {
        assertNull(describeConfigProblem(status("""{ "kind": "ok" }""")))
        assertNull(describeConfigProblem(status("""{ "kind": "unconfigured" }""")))
    }

    fun `test missing config dependencies are described`() {
        val status = status("""{ "kind": "missing", "failure": { "configPath": "/app/rslint.config.ts", "cause": "no jiti" } }""")

        assertEquals(
            "Cannot load /app/rslint.config.ts: no jiti. Install the project dependencies to enable Rslint for this config.",
            describeConfigProblem(status),
        )
    }

    fun `test plugin host and config errors are described`() {
        assertEquals(
            "Rslint ESLint plugin host failed: crashed",
            describeConfigProblem(status("""{ "kind": "plugin", "cause": "crashed" }""")),
        )
        assertEquals(
            "Rslint config error: Broken config",
            describeConfigProblem(status("""{ "kind": "error", "message": "Broken config" }""")),
        )
    }

    private fun status(json: String): JsonObject = JsonParser.parseString(json).asJsonObject
}
