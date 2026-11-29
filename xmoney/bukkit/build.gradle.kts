import co.xenastudios.gradle.ReleasePlatform

plugins {
    id("xena.kotlin-jvm")
    id("xena.fetched-libraries")
    id("com.gradleup.shadow")
    id("xyz.jpenilla.run-paper")
    // Shrinks xMoney.jar to build/r8/, against its line in gradle/jar-budgets.txt: the jar
    // that ships, and the one the boot tests run.
    id("xena.r8")
    // xmoney-v<version> releases every jar: this one, and the Fabric build's (below).
    id("xena.release")
}

group = "co.xenastudios"
// The plugin's version, the same as XMoneyPlugin.VERSION (checked below) and the Fabric jars'.
version = "2.0.0"
description = "xMoney for Paper, Folia, Spigot and CraftBukkit, 1.8.8 to the newest."

// What only some servers have (Paper's cached offline players, from 1.16), compiled against Paper's API, while main is compiled
// against Spigot 1.8.8's so it can't call what the oldest server lacks: platform-bukkit's way.
// Main calls these only once a check at startup found what they use; the JVM loads a class on
// first use, so an old server never loads them. Java 8 class files, like the rest.
val modern = sourceSets.create("modern")
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().matching { it.name in setOf("compileKotlin", "compileTestKotlin") }.configureEach {
    friendPaths.from(modern.output.classesDirs)
}
configurations.named(modern.compileClasspathConfigurationName) {
    attributes { attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 21) }
}

// Shaded into the jar and relocated to xMoney's own package, so each Xena plugin has its own
// core: the plugin, its API, the core and the platform. The stdlib and the YAML parser are
// downloaded (libraries:, or the loader below 1.16.5). The API's package keeps its name, so
// other plugins find it; its core types are relocated with the core (DECISIONS.md).
val shade = configurations.dependencyScope("shade")
val shadeClasspath = configurations.resolvable("shadeClasspath") { extendsFrom(shade.get()) }

dependencies {
    implementation(project(":xmoney:common"))
    implementation(project(":core:platform-bukkit"))
    compileOnly(libs.spigot.api.floor) { isTransitive = false }
    // Optional: %xmoney_balance% and the rest, when it's installed (Papi, the one class that calls it).
    compileOnly(libs.placeholderapi) { isTransitive = false }
    // Vault's and VaultUnlocked's API, shipped inside the jar unrelocated and unmodified (LGPL-3.0,
    // META-INF/licenses): plugins written for Vault find these classes in xMoney, which stands in
    // for Vault (r8/vault.pro keeps them whole).
    implementation(libs.vaultunlocked.api) { isTransitive = false }
    shade(libs.vaultunlocked.api) { isTransitive = false }
    compileOnly(project(":core:core-loader"))
    "modernImplementation"(project(":xmoney:common"))
    "modernImplementation"(project(":core:platform-bukkit"))
    "modernCompileOnly"(libs.paper.api)
    implementation(modern.output)
    for (module in listOf(
        ":xmoney:api", ":xmoney:common", ":core:platform-bukkit", ":core:core-jvm", ":core:core-common", ":core:core-api",
        ":core:core-loader",
    )) {
        shade(project(module)) { isTransitive = false }
    }
    // bStats (BukkitPlatform.metrics), with its base library, relocated below: bStats refuses
    // to run in its own package, so every plugin carries its own copy.
    shade(libs.bstats.bukkit)
    compileOnly(libs.bstats.bukkit)
    fetched(libs.kotlin.stdlib) { isTransitive = false }
    // The database drivers a server without them downloads when it opens the database (the
    // loader's on-demand libraries): Paper and Spigot ship both, so usually never.
    onDemand(libs.sqlite.jdbc) { isTransitive = false }
    onDemand(libs.mysql.connector) { isTransitive = false }
    fetched(libs.snakeyaml.engine.kmp.jvm) {
        exclude(group = "org.jetbrains.kotlin")
        exclude(group = "org.jetbrains")
    }
}

tasks.jar {
    from(modern.output)
}

tasks.processResources {
    val props = mapOf(
        "version" to project.version.toString(),
        "libraries" to fetchedCoordinates.get().joinToString("") { "\n  - $it" },
    )
    inputs.properties(props)
    filesMatching(listOf("plugin.yml", "paper-plugin.yml")) { expand(props) }
}

tasks.shadowJar {
    archiveFileName = "xMoney.jar"
    configurations = listOf(shadeClasspath.get())
    from(modern.output)
    relocate("co.xenastudios.core", "co.xenastudios.xmoney.core")
    relocate("org.bstats", "co.xenastudios.xmoney.bstats")
    exclude("META-INF/*.kotlin_module", "META-INF/maven/**")
    // Bukkit API only: Paper doesn't need to remap the jar at startup.
    manifest.attributes("paperweight-mappings-namespace" to "mojang")
}

tasks.assemble { dependsOn(tasks.shadowJar) }

// Paper's API, for R8 to see what the modern paths call.
val serverApi = configurations.dependencyScope("serverApi")
val serverApiClasspath = configurations.resolvable("serverApiClasspath") { extendsFrom(serverApi.get()) }
dependencies {
    "serverApi"(libs.paper.api)
    "serverApi"(libs.placeholderapi) { isTransitive = false }
}

xenaR8 {
    libraries.from(configurations.named("fetchedJars"), serverApiClasspath)
}

// The plugin's version is the one its code reports (/xmoney, the debug report).
val checkVersion = tasks.register("checkVersion") {
    group = "verification"
    description = "Checks XMoneyPlugin.VERSION is this build's version."
    val source = project(":xmoney:common").layout.projectDirectory.file("src/commonMain/kotlin/co/xenastudios/xmoney/XMoneyPlugin.kt")
    val expected = project.version.toString()
    inputs.file(source)
    doLast {
        val code = source.asFile.readText()
        check("VERSION: String = \"$expected\"" in code) { "XMoneyPlugin.VERSION isn't $expected, the build's version" }
    }
}
tasks.check { dependsOn(checkVersion) }

// ./gradlew :xmoney:bukkit:runServer (or runFolia): a server in run/ with the shrunk jar.
val minecraft = libs.versions.paper.get().substringBefore("-R0.1")
tasks.runServer {
    minecraftVersion(minecraft)
    pluginJars.setFrom(tasks.shrinkJar.flatMap { it.outputJar })
}
runPaper.folia.registerTask {
    minecraftVersion(minecraft)
    pluginJars.setFrom(tasks.shrinkJar.flatMap { it.outputJar })
}

// The Fabric jars come from platform-fabric's own build (DECISIONS.md, "platform-fabric"),
// which the release workflow runs first (`./gradlew -p core/platform-fabric collect`): each
// line's jar, its core relocated, in that build's build/libs. Locally, run it before a dry run.
val fabricLibs = rootProject.layout.projectDirectory.dir("core/platform-fabric/build/libs")
val fabricLines = listOf("1.20.1" to 17, "1.21.11" to 21, "26.3" to 25)
// And the NeoForge and Forge 1.20.1 jars, from platform-neoforge's own build the same way (`./gradlew
// -p core/platform-neoforge collect`; decisions/2026-11-28-neoforge-and-forge.md).
val neoForgeLibs = rootProject.layout.projectDirectory.dir("core/platform-neoforge/build/libs")
val neoForgeLines = listOf("1.21.1" to 21, "1.21.11" to 21, "26.3" to 25)

// The Sponge jar, one for API 8 (1.16.5) on, from xmoney/sponge's shrinkJar.
evaluationDependsOn(":xmoney:sponge")
val spongeJar = project(":xmoney:sponge").tasks.named<co.xenastudios.gradle.R8Shrink>("shrinkJar").flatMap { it.outputJar }

// The Hytale jar (experimental, not yet tried in-game), from xmoney/hytale's shrinkJar.
evaluationDependsOn(":xmoney:hytale")
val hytaleJar = project(":xmoney:hytale").tasks.named<co.xenastudios.gradle.R8Shrink>("shrinkJar").flatMap { it.outputJar }

xenaRelease {
    pluginId = "xmoney"
    displayName = "xMoney"
    folia = true
    modrinthId = "xmoney"
    // hangar.papermc.io/xena-studios/xMoney
    hangarId = "xMoney"
    // voxel.shop/product/10715
    voxelId = 10715
    // CurseForge: no projects yet (ROADMAP.md, the store table). Set curseForgeBukkitId and
    // curseForgeModsId once they exist; until then the release skips CurseForge.
    jar("bukkit") {
        platform = ReleasePlatform.BUKKIT
        file = tasks.named<co.xenastudios.gradle.R8Shrink>("shrinkJar").flatMap { it.outputJar }
        minecraft("1.8.8")
        java = 8
    }
    fabricLines.forEach { (line, java) ->
        jar("fabric-$line") {
            platform = ReleasePlatform.FABRIC
            file = fabricLibs.file("xmoney-fabric-${project.version}+$line.jar")
            gameVersions = listOf(line)
            this.java = java
        }
    }
    neoForgeLines.forEach { (line, java) ->
        jar("neoforge-$line") {
            platform = ReleasePlatform.NEOFORGE
            file = neoForgeLibs.file("xmoney-neoforge-${project.version}+$line.jar")
            gameVersions = listOf(line)
            this.java = java
            label = "NeoForge $line"
        }
    }
    // Forge 1.20.1, platform-neoforge's 1.20.1-forge node.
    jar("forge-1.20.1") {
        platform = ReleasePlatform.FORGE
        file = neoForgeLibs.file("xmoney-forge-${project.version}+1.20.1.jar")
        gameVersions = listOf("1.20.1")
        java = 17
        label = "Forge 1.20.1"
    }
    jar("sponge") {
        platform = ReleasePlatform.SPONGE
        file = spongeJar
        minecraft("1.16.5")
        java = 8
    }
    // To CurseForge's Hytale project once it exists: set curseForgeHytaleId = <its id> above. Until
    // then a dry run prints the upload and a real release skips it. Its game version is the Hytale
    // release the jar is built against (gradle/libs.versions.toml), as CurseForge's Hytale versions
    // name it: check it with a dry run that has CURSEFORGE_TOKEN set before the first release.
    jar("hytale") {
        platform = ReleasePlatform.HYTALE
        file = hytaleJar
        gameVersions = listOf(libs.versions.hytale.server.get())
        java = 25
        label = "Hytale (experimental)"
    }
}

// The release notes are the plugin's, one folder up.
tasks.named<co.xenastudios.gradle.ReleaseAssemble>("releaseAssemble") {
    changelogFile = rootProject.layout.projectDirectory.file("xmoney/CHANGELOG.md")
}
