import org.jetbrains.changelog.Changelog
import org.jetbrains.intellij.platform.gradle.TestFrameworkType
import org.jetbrains.intellij.platform.gradle.tasks.PrepareSandboxTask

plugins {
    id("org.jetbrains.kotlin.jvm") version "2.5.0"
    id("org.jetbrains.intellij.platform") version "2.20.1"
    id("org.jetbrains.changelog") version "2.5.0"
}

group = providers.gradleProperty("pluginGroup").get()
version = providers.gradleProperty("pluginVersion").get()

kotlin {
    jvmToolchain(25)
}

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.opentest4j:opentest4j:1.3.0")

    intellijPlatform {
        webstorm(providers.gradleProperty("platformVersion"))
        bundledPlugin("JavaScript")
        testFramework(TestFrameworkType.Platform)
    }
}

intellijPlatform {
    pluginConfiguration {
        version = providers.gradleProperty("pluginVersion")
        changeNotes = provider {
            with(changelog) {
                renderItem(
                    (getOrNull(project.version.toString()) ?: getUnreleased()).withHeader(false).withEmptySections(false),
                    Changelog.OutputType.HTML,
                )
            }
        }
        ideaVersion {
            sinceBuild = providers.gradleProperty("pluginSinceBuild")
            untilBuild = provider { null }
        }
    }
}

changelog {
    repositoryUrl = "https://github.com/ezze/rslint-jetbrains-plugin"
}

val workerDirectory = layout.projectDirectory.dir("worker")

val installWorkerDependencies = tasks.register<Exec>("installWorkerDependencies") {
    description = "Installs the lint worker build dependencies"
    workingDir = workerDirectory.asFile
    commandLine("pnpm", "install", "--frozen-lockfile")
    inputs.file(workerDirectory.file("package.json"))
    inputs.file(workerDirectory.file("pnpm-lock.yaml"))
    inputs.file(workerDirectory.file("pnpm-workspace.yaml"))
    outputs.dir(workerDirectory.dir("node_modules"))
}

val buildWorker = tasks.register<Exec>("buildWorker") {
    description = "Bundles the rslint lint worker from the rstack-editor submodule"
    dependsOn(installWorkerDependencies)
    workingDir = workerDirectory.asFile
    commandLine("pnpm", "build")
    inputs.file(workerDirectory.file("build.mjs"))
    inputs.file(workerDirectory.file("pnpm-lock.yaml"))
    inputs.dir(layout.projectDirectory.dir("rstack-editor/packages/vscode/src"))
    outputs.dir(workerDirectory.dir("dist"))
}

tasks.named<PrepareSandboxTask>("prepareSandbox") {
    dependsOn(buildWorker)
    from(workerDirectory.dir("dist")) {
        into(intellijPlatform.projectName.map { "$it/worker" })
    }
    from(layout.projectDirectory.file("LICENSE")) {
        into(intellijPlatform.projectName)
    }
}

val testWorker = tasks.register<Exec>("testWorker") {
    description = "Runs the lint worker through LSP against the pinned @rslint/core"
    group = "verification"
    dependsOn(buildWorker)
    workingDir = workerDirectory.asFile
    commandLine("pnpm", "test")
}

tasks.named("check") {
    dependsOn(testWorker)
}
