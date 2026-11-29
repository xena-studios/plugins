import co.xenastudios.gradle.ApiFloor
import co.xenastudios.gradle.R8Shrink
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// A Xena plugin as a Minestom library (decisions/2026-11-28-platform-minestom.md): Minestom has no
// plugin loader, so a server's own program adds `co.xenastudios.<id>:<id>-minestom` to its build
// and starts the plugin in a line, `XUtilitiesMinestom.start()`. Packaged the same way for every
// plugin:
//
//     plugins { id("xena.minestom-library") }
//     xenaMinestomLibrary { id = "xutilities"; entry = "co.xenastudios.xutilities.minestom.XUtilitiesMinestom" }
//     dependencies { implementation(project(":xutilities:common")) }
//
// 1. `shadowJar`: the plugin and the core, the core relocated to `co.xenastudios.<id>.core` as on
//    every platform, so two Xena plugins built on different cores never meet. Not the Kotlin
//    stdlib nor the YAML parser (snakeyaml-engine-kmp, okio, urlencoder): those are ordinary Maven
//    dependencies of the library, one copy for the whole program, which Maven Central's POM names
//    (xena.release-api). `META-INF/xena/minestom-entry.txt` names the entry class, for the test
//    server (core/platform-minestom/server) and R8.
// 2. `shrinkJar` (xena.r8): R8 against Minestom's floor, the stdlib and the parser, into the
//    package `<id>`, with the jar's line in gradle/jar-budgets.txt. The entry class keeps its name
//    and public members (R8Shrink reads the entry file), as the plugin's API does.
// 3. `checkApiFloor` and `checkApiNewest` (part of `check`): the shrunk jar's calls into Minestom's
//    and Adventure's packages against the floor build and the newest (ApiFloor), so a member a
//    newer build changed or took away fails the build instead of a server. What's only called
//    after a check is listed in api-floor.txt or api-newest.txt beside the build file.
plugins {
    id("xena.kotlin-jvm")
    id("com.gradleup.shadow")
    id("xena.r8")
}

val library = extensions.create<XenaMinestomLibraryExtension>("xenaMinestomLibrary")
val catalog = the<VersionCatalogsExtension>().named("libs")

dependencies {
    "implementation"(project(":core:platform-minestom"))
    "compileOnly"(catalog.findLibrary("minestom").get())
    "compileOnly"(catalog.findLibrary("slf4j-api").get())
}

// Java 25 class files, compiled against Java 25's API, as Minestom is (its positions are records).
kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_25
        freeCompilerArgs.set(freeCompilerArgs.get().map { if (it.startsWith("-Xjdk-release=")) "-Xjdk-release=25" else it })
    }
}
tasks.withType<JavaCompile>().configureEach { options.release = 25 }

// What the program has beside the library: Minestom (and the Adventure and SLF4J it brings), at
// the floor and at the newest build.
val minestomFloor = configurations.dependencyScope("minestomFloor")
val minestomLatest = configurations.dependencyScope("minestomLatest")
val minestomApi = configurations.resolvable("minestomFloorClasspath") { extendsFrom(minestomFloor.get()) }
val minestomNewest = configurations.resolvable("minestomNewestClasspath") { extendsFrom(minestomLatest.get()) }
dependencies {
    "minestomFloor"(catalog.findLibrary("minestom").get())
    "minestomLatest"(catalog.findLibrary("minestom-newest").get())
}

// The library's Maven dependencies, which its jar doesn't carry: every module (not a project of
// this build) on the runtime class path, the stdlib and the YAML parser.
val external = configurations.named("runtimeClasspath").map { runtime ->
    runtime.incoming.artifactView { componentFilter { it is ModuleComponentIdentifier } }.files
}

val entryFile = layout.buildDirectory.file("minestom-entry/META-INF/xena/minestom-entry.txt")
val writeEntry = tasks.register("minestomEntry") {
    description = "Writes META-INF/xena/minestom-entry.txt, naming the plugin's entry class."
    val entry = library.entry
    val out = entryFile
    inputs.property("entry", entry)
    outputs.file(out)
    doLast { out.get().asFile.apply { parentFile.mkdirs(); writeText(entry.get() + "\n") } }
}
tasks.named<ProcessResources>("processResources") {
    from(writeEntry.map { layout.buildDirectory.dir("minestom-entry") })
}

tasks.named<com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar>("shadowJar") {
    archiveClassifier = ""
    configurations = listOf(project.configurations.getByName("runtimeClasspath"))
    dependencies {
        exclude(dependency("org.jetbrains.kotlin:.*:.*"))
        exclude(dependency("org.jetbrains:annotations:.*"))
        exclude(dependency("it.krzeminski:.*:.*"))
        exclude(dependency("com.squareup.okio:.*:.*"))
        exclude(dependency("net.thauvin.erik.urlencoder:.*:.*"))
    }
    val id = library.id
    relocate("co.xenastudios.core", "co.xenastudios.${id.get()}.core")
    exclude("META-INF/*.kotlin_module", "META-INF/maven/**", "META-INF/versions/**", "META-INF/proguard/**", "META-INF/com.android.tools/**", "**/module-info.class")
}

tasks.named("assemble") { dependsOn("shadowJar") }

the<XenaR8Extension>().apply {
    packageName.convention(library.id)
    libraries.setFrom(minestomApi, external)
}

val shrinkJar = tasks.named<R8Shrink>("shrinkJar")

fun ApiFloor.configure(api: NamedDomainObjectProvider<out Configuration>, file: String, write: Boolean) {
    jar.set(shrinkJar.flatMap { it.outputJar })
    mapping.set(shrinkJar.flatMap { it.mapping })
    floor.from(api)
    allowed.set(layout.projectDirectory.file(file))
    update.set(write)
}
for ((name, api, file) in listOf(Triple("ApiFloor", minestomApi, "api-floor.txt"), Triple("ApiNewest", minestomNewest, "api-newest.txt"))) {
    val check = tasks.register<ApiFloor>("check$name") {
        group = "verification"
        description = "Fails if the shrunk jar calls Minestom API that $file doesn't list and ${if (name == "ApiFloor") "the floor build" else "the newest build"} lacks."
        configure(api, file, write = false)
        inputs.file(allowed).optional().withPropertyName("allowed").withPathSensitivity(PathSensitivity.NONE)
    }
    tasks.register<ApiFloor>("update$name") {
        group = "verification"
        description = "Writes $file: the Minestom API members the shrunk jar uses that ${if (name == "ApiFloor") "the floor build" else "the newest build"} lacks."
        configure(api, file, write = true)
        outputs.file(allowed)
    }
    tasks.named("check") { dependsOn(check) }
}
