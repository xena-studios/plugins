import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// The core on NeoForge, built once per Minecraft line (settings.gradle.kts): this script runs for
// each version's node, with `sc.current` the version, and for Forge 1.20.1's. Not a mod of its
// own: a plugin bundles it with the core, as on Fabric. NeoForge runs Mojang's names from 1.20.5
// on, so nothing is remapped; Forge 1.20.1 runs SRG names, so a mod's shrunk jar is (xena.neoforge-mod).
plugins {
    kotlin("jvm")
}

// ModDevGradle for NeoForge, or its legacy plugin for Forge 1.20.1 (the same plugin's jar).
val forge = sc.current.project.endsWith("-forge")
if (forge) {
    apply(plugin = "net.neoforged.moddev.legacyforge")
    configure<net.neoforged.moddevgradle.legacyforge.dsl.LegacyForgeExtension> { version = sc.properties["deps.forge"] }
} else {
    apply(plugin = "net.neoforged.moddev")
    configure<net.neoforged.moddevgradle.dsl.NeoForgeExtension> { version = sc.properties["deps.neoforge"] }
}

group = "co.xenastudios.core"
version = "0.0.0+${sc.current.project}"
description = "The rewrite's core on NeoForge, server-side: one jar per Minecraft line."
base.archivesName = "platform-neoforge"

// Minecraft's Java decides the bytecode: 17 for 1.20.1, 21 for 1.21.x, 25 for 26.1 and later.
val requiredJava: JavaVersion = when {
    sc.current.parsed >= "26.1" -> JavaVersion.VERSION_25
    sc.current.parsed >= "1.20.5" -> JavaVersion.VERSION_21
    else -> JavaVersion.VERSION_17
}

repositories {
    mavenCentral()
}

dependencies {
    // The Kotlin stdlib, which the server gets from Kotlin for Forge: the rewrite's version, as
    // the line's Kotlin for Forge carries it (stonecutter.properties.toml).
    compileOnly(kotlin("stdlib"))

    // The core, from the root build (settings.gradle.kts): its JVM side brings the family's
    // board, YAML, JDBC and the library loader the drivers are fetched with.
    api("co.xenastudios.core:core-jvm")

    testImplementation(kotlin("test"))
    testImplementation("co.xenastudios.core:core-testing")
}

java {
    sourceCompatibility = requiredJava
    targetCompatibility = requiredJava
    toolchain.languageVersion = JavaLanguageVersion.of(requiredJava.majorVersion)
}

kotlin {
    // As the core's modules: nothing public by accident, and warnings fail the build.
    explicitApi()
    jvmToolchain(requiredJava.majorVersion.toInt())
    compilerOptions {
        jvmTarget = JvmTarget.fromTarget(requiredJava.majorVersion)
        allWarningsAsErrors = true
        // Forge 1.20.1 deprecates vanilla's registries (BuiltInRegistries) for its own, which are
        // the same ones: its node doesn't warn of deprecations, which the NeoForge lines still check.
        if (forge) freeCompilerArgs.add("-Xwarning-level=DEPRECATION:disabled")
    }
}

// ModDevGradle puts Minecraft and NeoForge on the main code's class path only (its unit tests run
// a whole game). The tests here need Minecraft's plain classes (text, Brigadier), not a game.
sourceSets.test {
    compileClasspath += sourceSets.main.get().compileClasspath
    runtimeClasspath += sourceSets.main.get().compileClasspath
}

// The world hooks' mixins on Forge 1.20.1, which runs SRG names: Mixin's annotation processor
// writes their refmap (what each injection's Mojang-named target is called in SRG) into this jar,
// and the SRG names of their own shadowed members, which the mod's jar is remapped with once its
// core is relocated (xena.neoforge-mod). Both go in the jar under fixed names, for the mod's build.
if (forge) {
    repositories {
        maven("https://repo.spongepowered.org/repository/maven-public/") {
            name = "Sponge"
            content { includeGroup("org.spongepowered") }
        }
    }
    dependencies {
        "annotationProcessor"("org.spongepowered:mixin:0.8.7:processor")
    }
    val mixin = extensions.getByType<net.neoforged.moddevgradle.legacyforge.dsl.MixinExtension>()
    mixin.add(sourceSets.main.get(), "xena-world.refmap.json")
    tasks.jar {
        // Where ModDevGradle has the processor write them: build/mixin/<refmap>.mappings.tsrg.
        dependsOn(tasks.compileJava)
        from(layout.buildDirectory.file("mixin/xena-world.refmap.json.mappings.tsrg")) {
            into("META-INF/xena")
            rename { "world-mixins.tsrg" }
        }
    }
}

// The world hooks' mixins' config, written with this line's Java for its compatibility level,
// as platform-fabric's is; the mod carrying them relocates and names it (xena.neoforge-mod).
tasks.processResources {
    val java = "JAVA_" + minOf(requiredJava.majorVersion.toInt(), 21)
    inputs.property("java", java)
    // Forge 1.20.1's names the mixins' targets through the refmap (above), which the config names.
    val refmap = if (forge) "\n  \"refmap\": \"xena-world.refmap.json\"," else ""
    inputs.property("refmap", refmap)
    filesMatching("xena-world.mixins.json") { expand("java" to java, "refmap" to refmap) }
}

tasks.test {
    // Minecraft's classes start its logging, which writes logs/ where the tests run.
    val runIn = layout.buildDirectory.dir("test-run")
    workingDir(runIn)
    doFirst { runIn.get().asFile.mkdirs() }
    useJUnitPlatform()
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
