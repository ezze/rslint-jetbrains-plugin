import org.jetbrains.changelog.Changelog
import org.jetbrains.changelog.date
import org.jetbrains.intellij.platform.gradle.TestFrameworkType
import org.jetbrains.intellij.platform.gradle.tasks.PrepareSandboxTask
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.jvm.JvmTargetValidationMode
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

plugins {
    id("org.jetbrains.kotlin.jvm") version "2.5.0"
    id("org.jetbrains.intellij.platform") version "2.20.1"
    id("org.jetbrains.changelog") version "2.5.0"
    id("org.jetbrains.kotlinx.kover") version "0.9.11"
}

group = providers.gradleProperty("pluginGroup").get()
version = providers.gradleProperty("pluginVersion").get()

// Set by settings.gradle.kts when an installed IDE of the target platform is found.
val localPlatform: File? = (extra.properties["rslintJetbrainsPlugin.localPlatform"] as String?)?.let(::File)
val localRuntime: File? = localPlatform?.let { platform ->
    listOf("jbr", "Contents/jbr/Contents/Home").map(platform::resolve).firstOrNull(File::isDirectory)
}

kotlin {
    if (localRuntime == null) {
        jvmToolchain(25)
    } else {
        compilerOptions.jvmTarget = JvmTarget.JVM_25
    }
}

if (localRuntime != null) {
    // The IntelliJ Platform plugin sets a JDK toolchain convention, which can't be resolved without provisioning.
    // There are no Java sources, so Java tasks just use the JDK running Gradle, whatever its target is.
    tasks.withType<KotlinJvmCompile>().configureEach {
        kotlinJavaToolchain.jdk.use(localRuntime, JavaVersion.VERSION_25)
        jvmTargetValidationMode = JvmTargetValidationMode.IGNORE
    }
    java {
        toolchain.languageVersion = JavaLanguageVersion.of(JavaVersion.current().majorVersion)
    }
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
        if (localPlatform != null) {
            local(localPlatform.path)
        } else {
            webstorm(providers.gradleProperty("platformVersion"))
        }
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
                    (getOrNull(project.version.toString()) ?: getLatest()).withHeader(false).withEmptySections(false),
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
    // Sections are headed as "## 1.2.3 (2026-12-31)" and "## Unreleased" and list changes without groups;
    // the unreleased section exists only while it has changes.
    header = provider { "${version.get()} (${date()})" }
    unreleasedTerm = "Unreleased"
    groups.empty()
    keepUnreleasedSection = false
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

// The worker is needed in the sandboxes of the IDE, tests and searchable options alike.
tasks.withType<PrepareSandboxTask>().configureEach {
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

kover {
    reports {
        verify {
            rule {
                minBound(90)
            }
        }
    }
}
