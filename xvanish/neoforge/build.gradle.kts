import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// xVanish as a NeoForge mod, one jar per Minecraft line (core/platform-neoforge's nodes for
// the same versions): a branch of that build, in the plugin's own folder (ROADMAP.md,
// Architecture). Booted by scripts/boot-neoforge.sh with boot-checks.txt beside it.
plugins {
    kotlin("jvm")
    // How every Xena mod is packaged (build-logic): the core bundled and relocated to xVanish'
    // package, shrunk by R8 against the jar's line in gradle/jar-budgets.txt; the YAML parser
    // downloaded at startup (NeoForgeLibraries), pinned in gradle/library-pins.txt.
    id("xena.neoforge-mod")
}

xenaNeoForgeMod {
    id = "xvanish"
}

// ModDevGradle for NeoForge, or its legacy plugin for Forge 1.20.1's node, as the adapter.
val forge = sc.current.project.endsWith("-forge")
if (forge) {
    apply(plugin = "net.neoforged.moddev.legacyforge")
    configure<net.neoforged.moddevgradle.legacyforge.dsl.LegacyForgeExtension> { version = sc.properties["deps.forge"] }
} else {
    apply(plugin = "net.neoforged.moddev")
    configure<net.neoforged.moddevgradle.dsl.NeoForgeExtension> { version = sc.properties["deps.neoforge"] }
}
// xVanish's own mixins (a player placed, a broadcast), in Mojang's names. On Forge 1.20.1, which
// runs SRG names, Mixin's annotation processor writes their refmap (ModDevGradle's `mixin`; their
// package is xVanish's own, which nothing relocates), and the manifest lists their config, as
// Forge reads it (decisions/2026-11-28-world-hooks-on-forge-1-20-1.md).
xenaNeoForgeMod.mixinConfigs = listOf("xvanish.mixins.json")
if (forge) {
    repositories {
        maven("https://repo.spongepowered.org/repository/maven-public/") {
            name = "Sponge"
            content { includeGroup("org.spongepowered") }
        }
    }
    dependencies { "annotationProcessor"("org.spongepowered:mixin:0.8.7:processor") }
    extensions.getByType<net.neoforged.moddevgradle.legacyforge.dsl.MixinExtension>().add(sourceSets.main.get(), "xvanish.refmap.json")
}

version = "1.0.0+${sc.current.version}"
base.archivesName = if (forge) "xvanish-forge" else "xvanish-neoforge"

// As the adapter: Minecraft's Java decides the bytecode.
val requiredJava: JavaVersion = when {
    sc.current.parsed >= "26.1" -> JavaVersion.VERSION_25
    sc.current.parsed >= "1.20.5" -> JavaVersion.VERSION_21
    else -> JavaVersion.VERSION_17
}

repositories {
    mavenCentral()
    // Kotlin for Forge, for runServer: a server gets it as a mod.
    maven("https://thedarkcolour.github.io/KotlinForForge/") {
        name = "KotlinForForge"
        content { includeGroup("thedarkcolour") }
    }
}

configure<net.neoforged.moddevgradle.dsl.ModDevExtension> {
    runs {
        register("server") {
            server()
            // One server folder per version, so worlds from different Minecraft versions never meet.
            gameDirectory = file("run")
        }
    }
    mods {
        register("xvanish") {
            sourceSet(sourceSets.main.get())
        }
    }
}

dependencies {
    compileOnly(kotlin("stdlib"))
    // The stdlib on runServer's server, as Kotlin for Forge brings it to a real one.
    if (!forge) runtimeOnly("thedarkcolour:kotlinforforge-neoforge:${sc.properties["deps.kff"]}")

    // The adapter for this version.
    val adapter = project(":${sc.current.project}")
    implementation(adapter)
    implementation("co.xenastudios.core:core-jvm")
    implementation("co.xenastudios:xvanish-common")
    "bundle"(adapter) { isTransitive = false }
    "bundle"("co.xenastudios:xvanish-common")
    "bundle"("co.xenastudios.core:core-jvm")

    // Downloaded into config/xena/libraries/ as the mod starts (the adapter's NeoForgeLibraries),
    // as the Fabric jar's are: 870 KiB the jar doesn't carry.
    // The JDBC drivers the core fetches when the database needs one (NeoForgePlatform.drivers).
    onDemand(libs.sqlite.jdbc) { isTransitive = false }
    onDemand(libs.mysql.connector) { isTransitive = false }
    fetched(libs.snakeyaml.engine.kmp.jvm) {
        exclude(group = "org.jetbrains.kotlin")
        exclude(group = "org.jetbrains")
    }
}

java {
    sourceCompatibility = requiredJava
    targetCompatibility = requiredJava
    toolchain.languageVersion = JavaLanguageVersion.of(requiredJava.majorVersion)
}

kotlin {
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

tasks.processResources {
    val props = mapOf(
        "version" to project.version.toString(),
        "minecraft" to sc.properties["mod.mc_compat"],
        "loader" to sc.properties[if (forge) "mod.forge_compat" else "mod.neoforge_compat"],
        "kff" to sc.properties["mod.kff_compat"],
    )
    inputs.properties(props)
    filesMatching(listOf("META-INF/neoforge.mods.toml", "META-INF/mods.toml")) { expand(props) }
    // The mixin config for this line's Java (Mixin knows levels to 21), and on Forge its refmap.
    val mixin = mapOf(
        "java" to "JAVA_" + minOf(requiredJava.majorVersion.toInt(), 21),
        "refmap" to if (forge) "\n  \"refmap\": \"xvanish.refmap.json\"," else "",
    )
    inputs.properties(mixin)
    filesMatching("xvanish.mixins.json") { expand(mixin) }
}
