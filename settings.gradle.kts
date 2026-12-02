import groovy.json.JsonSlurper

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0" apply false
}

rootProject.name = "rslint-jetbrains-plugin"

// Developer machines reuse an installed IDE of the target platform and its JetBrains Runtime instead of downloading
// and extracting them (several GB). CI always downloads the IDE to build reproducibly. JDK toolchains are provisioned
// only for downloaded IDEs: a local IDE build compiles with the IDE's JetBrains Runtime.
val localPlatform: File? = findLocalPlatform()

gradle.beforeProject {
    extensions.extraProperties["rslintJetbrainsPlugin.localPlatform"] = localPlatform?.path
}

if (localPlatform == null) {
    apply(plugin = "org.gradle.toolchains.foojay-resolver-convention")
}

fun findLocalPlatform(): File? {
    providers.gradleProperty("rslintJetbrainsPlugin.platformPath").orNull?.let { return File(it) }
    val download = providers.gradleProperty("rslintJetbrainsPlugin.downloadPlatform").orNull == "true"
    if (download || providers.environmentVariable("CI").isPresent) {
        return null
    }
    val home = System.getProperty("user.home")
    val localAppData = System.getenv("LOCALAPPDATA")
    val roots = listOfNotNull(
        "/opt",
        "/snap",
        "$home/.local/share/JetBrains/Toolbox/apps",
        "/Applications",
        "$home/Applications",
        "$home/Library/Application Support/JetBrains/Toolbox/apps",
        localAppData?.let { "$it/Programs" },
        localAppData?.let { "$it/JetBrains/Toolbox/apps" },
        System.getenv("ProgramFiles")?.let { "$it/JetBrains" },
    )
    return roots.asSequence()
        .map(::File)
        .filter(File::isDirectory)
        .flatMap { root -> root.walkTopDown().maxDepth(4).filter { it.name == "product-info.json" } }
        .filter(::isTargetPlatform)
        // On macOS, product-info.json is located in <IDE>.app/Contents/Resources.
        .map { if (it.parentFile.name == "Resources") it.parentFile.parentFile.parentFile else it.parentFile }
        .firstOrNull()
}

// WebStorm and IntelliJ IDEA Ultimate of the minimal supported branch bundle the JavaScript plugin.
fun isTargetPlatform(productInfo: File): Boolean {
    val info = runCatching { JsonSlurper().parse(productInfo) as Map<*, *> }.getOrNull() ?: return false
    val branch = providers.gradleProperty("pluginSinceBuild").get()
    return info["productCode"] in setOf("WS", "IU") && info["buildNumber"].toString().startsWith("$branch.")
}
