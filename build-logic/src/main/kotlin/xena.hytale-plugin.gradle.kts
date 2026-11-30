import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// A Xena plugin's Hytale jar (experimental, M19), packaged the same way for every plugin
// (decisions/2026-11-28-platform-hytale.md):
//
//     plugins { id("xena.hytale-plugin") }
//     xenaHytalePlugin { id = "xutilities" }
//     dependencies { implementation(project(":xutilities:common")) }
//
// with the plugin's `src/main/resources/manifest.json` (`${version}` is filled in) naming its
// main class (`Main`), which extends platform-hytale's HytaleBootstrap.
//
// 1. Java 25 class files, as Hytale's server is.
// 2. `shadowJar`: the plugin, the core and everything they run on, the Kotlin stdlib and the YAML
//    parser too: Hytale has no library loader and no Kotlin language provider. The core moves to
//    `co.xenastudios.<id>.core` and the libraries to `co.xenastudios.<id>.libs`, so two Xena
//    plugins never share a `kotlin.Unit`, whatever Hytale's class loaders let plugins see.
// 3. `shrinkJar` (xena.r8): R8 against Hytale's server, into the package `<id>`, with the jar's
//    line in gradle/jar-budgets.txt. The server is compile-only and never in the jar: its licence
//    forbids shipping any of it.
plugins {
    id("xena.kotlin-jvm")
    id("xena.fetched-libraries")
    id("com.gradleup.shadow")
    id("xena.r8")
}

val plugin = extensions.create<XenaHytalePluginExtension>("xenaHytalePlugin")
val catalog = the<VersionCatalogsExtension>().named("libs")

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_25
        freeCompilerArgs.set(listOf("-Xjdk-release=25"))
    }
}
tasks.withType<JavaCompile>().configureEach { options.release.set(25) }

dependencies {
    "implementation"(project(":core:platform-hytale"))
    "compileOnly"(catalog.findLibrary("hytale-server").get())
    // bStats (HytalePlatform.metrics), with its base library, in the jar and relocated below: bStats
    // refuses to run in its own package, and a copy of its own keeps each plugin's service apart.
    // A plugin that never calls metrics has it shrunk away.
    "runtimeOnly"(catalog.findLibrary("bstats-hytale").get())
}

// What the server has beside the jar, for R8: the server itself, which carries its libraries.
val hytaleServer = configurations.dependencyScope("hytaleServer")
val hytaleServerClasspath = configurations.resolvable("hytaleServerClasspath") { extendsFrom(hytaleServer.get()) }
dependencies {
    "hytaleServer"(catalog.findLibrary("hytale-server").get())
}

tasks.processResources {
    val props = mapOf("version" to project.version.toString())
    inputs.properties(props)
    filesMatching("manifest.json") { expand(props) }
}

tasks.named<com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar>("shadowJar") {
    archiveClassifier = ""
    configurations = listOf(project.configurations.getByName("runtimeClasspath"))
    val id = plugin.id
    val libs = id.map { "co.xenastudios.$it.libs" }
    relocate("co.xenastudios.core", "co.xenastudios.${id.get()}.core")
    relocate("kotlin", "${libs.get()}.kotlin")
    relocate("kotlinx", "${libs.get()}.kotlinx")
    relocate("it.krzeminski", "${libs.get()}.krzeminski")
    relocate("okio", "${libs.get()}.okio")
    relocate("net.thauvin", "${libs.get()}.thauvin")
    relocate("org.bstats", "co.xenastudios.${id.get()}.bstats")
    // Compile-time annotations, read by no one at runtime.
    exclude("org/jetbrains/annotations/**", "org/intellij/**")
    exclude("META-INF/*.kotlin_module", "META-INF/maven/**", "META-INF/versions/**", "META-INF/proguard/**", "META-INF/com.android.tools/**", "**/module-info.class", "kotlin/**/*.kotlin_builtins")
}

tasks.named("assemble") { dependsOn("shadowJar") }

the<XenaR8Extension>().apply {
    packageName.convention(plugin.id)
    // Only the server's: everything else is in the jar.
    libraries.setFrom(hytaleServerClasspath)
}
