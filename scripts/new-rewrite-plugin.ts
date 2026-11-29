// Starts a plugin in the repo's layout (ROADMAP.md, Architecture): a skeleton that builds and
// passes its tests, from one command.
//
//   node scripts/new-rewrite-plugin.ts <id> <Name> [--platforms[=<platform>,...]] [--no-build | --no-mods]
//   node scripts/new-rewrite-plugin.ts xshop Shop --platforms
//   node scripts/new-rewrite-plugin.ts xshop Shop --platforms=bukkit,fabric
//
// The id is the plugin's lowercase name: its folder, packages, command and permission prefix.
// The name follows the id's first letter, as it's shown: xShop. It writes:
//   <id>/api      the API other plugins compile against (xena.kmp-api: JVM and wasmWasi, its
//                 signatures committed in <id>/api/api/ and checked by `check`);
//   <id>/common   the plugin's logic (xena.kmp): its config, permissions and command, and a
//                 test that runs the command on core-testing's fake platform;
// and with --platforms, an adapter per platform, each starting the same plugin on that
// platform's core and registering its command, as xUtilities' and zChat's do (all of them, or
// the ones named):
//   <id>/bukkit   Paper, Folia, Spigot and CraftBukkit, 1.8.8 on: the core loader's Java shim
//                 as main class, plugin.yml and paper-plugin.yml, R8 (xena.r8);
//   <id>/fabric   the Fabric mod, a branch of core/platform-fabric's own build (xena.fabric-mod),
//                 one jar per Minecraft line;
//   <id>/neoforge the NeoForge mod (and Forge 1.20.1's), a branch of core/platform-neoforge's
//                 own build (xena.neoforge-mod);
//   <id>/sponge   the Sponge plugin, API 8 on (xena.sponge-plugin);
//   <id>/minestom the Minestom library a server's program starts (xena.minestom-library);
//   <id>/hytale   the Hytale plugin, experimental (xena.hytale-plugin);
//   <id>/velocity and <id>/bungee  the proxy side, on the core loader's shims.
// Each has a boot-checks.txt for its boot script. Each jar gets a line in gradle/jar-budgets.txt,
// and the Fabric and NeoForge mods their branch in those builds' settings.gradle.kts.
//
// Then it writes the API's signatures and the adapters' API lists (api-floor.txt, api-newest.txt:
// what the core calls only after checking the server has it), and builds what it wrote (not with
// --no-build): the root build's projects, then the Fabric and NeoForge builds' nodes (not with
// --no-mods, for CI, which builds those in jobs of their own). The brand is the brand repo's
// `pnpm new-plugin`, and the docs, store pages and release setup (xena.release) are written by
// hand (CONTRIBUTING.md, "Adding a plugin"); this is the code.
import fs from "node:fs";
import path from "node:path";
import { execFileSync } from "node:child_process";

const ROOT = path.resolve(import.meta.dirname, "..");
const PLATFORMS = ["bukkit", "fabric", "neoforge", "sponge", "minestom", "hytale", "velocity", "bungee"] as const;
type Platform = (typeof PLATFORMS)[number];

const args = process.argv.slice(2);
const flags = args.filter((a) => a.startsWith("--"));
const [id, name] = args.filter((a) => !a.startsWith("--"));
const fail = (message: string): never => {
  console.error(message);
  process.exit(1);
};
let platforms: Platform[] = [];
let build = true;
let mods = true;
for (const flag of flags) {
  if (flag === "--no-build") build = false;
  else if (flag === "--no-mods") mods = false;
  else if (flag === "--platforms") platforms = [...PLATFORMS];
  else if (flag.startsWith("--platforms=")) {
    const named = flag.slice("--platforms=".length).split(",").filter(Boolean);
    for (const p of named) if (!(PLATFORMS as readonly string[]).includes(p)) fail(`${p} isn't a platform; the platforms are ${PLATFORMS.join(", ")}`);
    platforms = PLATFORMS.filter((p) => named.includes(p));
  } else fail(`Unknown option ${flag}`);
}
if (!id || !name) fail("Usage: node scripts/new-rewrite-plugin.ts <id> <Name> [--platforms[=<platform>,...]] [--no-build | --no-mods], such as: node scripts/new-rewrite-plugin.ts xshop Shop --platforms");
if (!/^[a-z][a-z0-9]{1,30}$/.test(id)) fail(`${id}: an id is lowercase letters and digits, such as xshop`);
if (!/^[A-Z][A-Za-z0-9]*$/.test(name)) fail(`${name}: a name is a capitalised word, such as Shop`);
if (fs.existsSync(path.join(ROOT, id))) fail(`${id}/ already exists`);
const has = (p: Platform) => platforms.includes(p);

const display = id[0] + name; // xShop
const Class = display[0].toUpperCase() + display.slice(1); // XShop
const pkg = `co.xenastudios.${id}`;
const dir = pkg.replace(/\./g, "/");
const VERSION = "0.1.0";

const files: Record<string, string> = {};

// The API.
files[`${id}/api/build.gradle.kts`] = `plugins {
    id("xena.kmp-api")
}

group = "co.xenastudios"
description = "${display}'s API, for other plugins: the same on every platform."
`;
files[`${id}/api/src/commonMain/kotlin/${dir}/api/${Class}Api.kt`] = `package ${pkg}.api

/**
 * ${display}'s API for other plugins, the same on every platform. Platform-neutral and by UUID;
 * \`CompletableFuture\` for I/O on the JVM, no value classes or \`suspend\` in signatures
 * (ROADMAP.md, Developer APIs).
 */
public interface ${Class}Api {
    /** The running ${display}'s version. */
    public val version: String
}
`;

// The logic.
files[`${id}/common/build.gradle.kts`] = `plugins {
    id("xena.kmp")
}

group = "co.xenastudios"
description = "${display}'s logic, for every platform: nothing from java.* or a platform."

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":${id}:api"))
            implementation(project(":core:core-common"))
        }
        commonTest.dependencies {
            implementation(project(":core:core-testing"))
        }
    }
}
`;
files[`${id}/common/src/commonMain/kotlin/${dir}/${Class}.kt`] = `package ${pkg}

import ${pkg}.api.${Class}Api
import co.xenastudios.core.common.command.CommandDispatcher
import co.xenastudios.core.common.command.CommandRegistrar
import co.xenastudios.core.common.command.CommandTree
import co.xenastudios.core.common.command.commands
import co.xenastudios.core.common.config.Config
import co.xenastudios.core.common.config.ConfigKey
import co.xenastudios.core.common.config.ConfigSchema
import co.xenastudios.core.common.permission.Permission
import co.xenastudios.core.common.permission.PermissionDefault
import co.xenastudios.core.common.permission.PermissionRegistrar
import co.xenastudios.core.common.permission.PermissionSet
import co.xenastudios.core.common.platform.Platform
import co.xenastudios.core.common.text.Component

/** ${display}'s config. */
public object ${Class}Config : ConfigSchema(1, "${display}'s settings.") {
    // TODO: ${display}'s settings.
    public val enabled: ConfigKey<Boolean> = boolean("enabled", true, "Whether ${display} is on.")
}

/** ${display}'s permissions. */
public object ${Class}Permissions : PermissionSet("${id}") {
    public val use: Permission = permission("use", "Use /${id}.", PermissionDefault.EVERYONE)
}

/**
 * The plugin, the same on every platform: each platform's adapter makes one with its
 * [Platform], its [registrar] for commands and [permissionRegistrar] for permissions, then calls
 * [enable] on the global thread and [disable] as the server stops. [settings] gives the config.
 * The tests run the [dispatcher] directly.
 */
public class ${Class}(
    private val platform: Platform,
    private val registrar: CommandRegistrar? = null,
    private val permissionRegistrar: PermissionRegistrar? = null,
    private val settings: () -> Config = { ${Class}Config.defaults },
) : ${Class}Api {

    override val version: String get() = VERSION

    /** What runs the plugin's commands. */
    public val dispatcher: CommandDispatcher = CommandDispatcher(commands(), platform.clock, platform.log)

    /** Puts the plugin's commands and permissions on the server. On the global thread. */
    public fun enable() {
        permissionRegistrar?.sync(${Class}Permissions.permissions)
        registrar?.sync(dispatcher)?.forEach { platform.log.warn(it) }
        platform.log.info("${display} \$VERSION enabled")
    }

    /** Takes the plugin's commands off the server, as it stops. */
    public fun disable() {
        registrar?.clear()
    }

    // TODO: ${display}'s commands.
    private fun commands(): CommandTree = commands {
        root("${id}", "Shows ${display}'s version.", permission = ${Class}Permissions.use) {
            executes { ctx -> ctx.reply(Component.text("${display} \$VERSION")) }
        }
    }

    public companion object {
        /** ${display}'s id: its folder, command and permission prefix. */
        public const val ID: String = "${id}"

        /** ${display}'s name, as it's shown. */
        public const val NAME: String = "${display}"

        /** ${display}'s version, the same as its adapters' builds. */
        public const val VERSION: String = "${VERSION}"
    }
}
`;
files[`${id}/common/src/commonTest/kotlin/${dir}/${Class}Test.kt`] = `package ${pkg}

import co.xenastudios.core.common.command.CommandResult
import co.xenastudios.core.common.config.Configs
import co.xenastudios.core.testing.FakeCommandSource
import co.xenastudios.core.testing.FakePlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** ${display}, run the way its adapters run it: commands typed on the fake platform. */
class ${Class}Test {

    private val platform = FakePlatform()
    private val plugin = ${Class}(platform)

    @Test
    fun theCommandSaysTheVersion() {
        val console = FakeCommandSource.console()
        assertEquals(CommandResult.Ran, plugin.dispatcher.dispatch(console, "${id}"))
        assertEquals(listOf("${display} \${${Class}.VERSION}"), console.replies)
    }

    @Test
    fun theDefaultConfigHasEverySetting() {
        assertTrue("enabled: true" in Configs.defaultText(${Class}Config))
    }
}
`;

// What every adapter's boot checks look for: the plugin started, and its command answers.
const bootChecks = (how: string) => `# ${display} ${how}.
logged: ${display} ${VERSION} enabled
run: ${id}
expect: ${display} ${VERSION}
`;
// The version every adapter's build has, the same as ${Class}.VERSION.
const versionLine = `// The plugin's version, the same as ${Class}.VERSION in common/.
version = "${VERSION}"`;
const modVersionLine = `// The plugin's version, the same as ${Class}.VERSION in common/, and the Minecraft line.
version = "${VERSION}+\${sc.current.version}"`;
// The modules a jar on the core loader's shim carries, relocated to the plugin's package.
const shaded = (platform: string) =>
  [`:${id}:api`, `:${id}:common`, `:core:${platform}`, ":core:core-jvm", ":core:core-common", ":core:core-api", ":core:core-loader"].map((m) => `"${m}"`).join(", ");

if (has("bukkit")) {
  files[`${id}/bukkit/build.gradle.kts`] = `plugins {
    id("xena.kotlin-jvm")
    id("xena.fetched-libraries")
    id("com.gradleup.shadow")
    id("xyz.jpenilla.run-paper")
    // Shrinks ${display}.jar to build/r8/, against its line in gradle/jar-budgets.txt: the jar
    // that ships, and the one the boot tests run.
    id("xena.r8")
}

group = "co.xenastudios"
${versionLine}
description = "${display} for Paper, Folia, Spigot and CraftBukkit, 1.8.8 to the newest."

// Shaded into the jar and relocated to ${display}'s own package, so each Xena plugin has its own
// core: the plugin, its API, the core and the platform. The stdlib and the YAML parser are
// downloaded (libraries:, or the loader below 1.16.5).
val shade = configurations.dependencyScope("shade")
val shadeClasspath = configurations.resolvable("shadeClasspath") { extendsFrom(shade.get()) }

dependencies {
    implementation(project(":${id}:common"))
    implementation(project(":core:platform-bukkit"))
    compileOnly(libs.spigot.api.floor) { isTransitive = false }
    compileOnly(project(":core:core-loader"))
    for (module in listOf(${shaded("platform-bukkit")})) {
        shade(project(module)) { isTransitive = false }
    }
    // bStats (BukkitPlatform.metrics), relocated below: bStats refuses to run in its own package.
    shade(libs.bstats.bukkit)
    compileOnly(libs.bstats.bukkit)
    fetched(libs.kotlin.stdlib) { isTransitive = false }
    fetched(libs.snakeyaml.engine.kmp.jvm) {
        exclude(group = "org.jetbrains.kotlin")
        exclude(group = "org.jetbrains")
    }
}

tasks.processResources {
    val props = mapOf(
        "version" to project.version.toString(),
        "libraries" to fetchedCoordinates.get().joinToString("") { "\\n  - \$it" },
    )
    inputs.properties(props)
    filesMatching(listOf("plugin.yml", "paper-plugin.yml")) { expand(props) }
}

tasks.shadowJar {
    archiveFileName = "${display}.jar"
    configurations = listOf(shadeClasspath.get())
    relocate("co.xenastudios.core", "${pkg}.core")
    relocate("org.bstats", "${pkg}.bstats")
    exclude("META-INF/*.kotlin_module", "META-INF/maven/**")
    // Bukkit API only: Paper doesn't need to remap the jar at startup.
    manifest.attributes("paperweight-mappings-namespace" to "mojang")
}

tasks.assemble { dependsOn(tasks.shadowJar) }

// Paper's API, for R8 to see what platform-bukkit's modern paths call.
val serverApi = configurations.dependencyScope("serverApi")
val serverApiClasspath = configurations.resolvable("serverApiClasspath") { extendsFrom(serverApi.get()) }
dependencies {
    "serverApi"(libs.paper.api)
}

xenaR8 {
    libraries.from(configurations.named("fetchedJars"), serverApiClasspath)
}

// ./gradlew :${id}:bukkit:runServer (or runFolia): a server in run/ with the shrunk jar.
val minecraft = libs.versions.paper.get().substringBefore("-R0.1")
tasks.runServer {
    minecraftVersion(minecraft)
    pluginJars.setFrom(tasks.shrinkJar.flatMap { it.outputJar })
}
runPaper.folia.registerTask {
    minecraftVersion(minecraft)
    pluginJars.setFrom(tasks.shrinkJar.flatMap { it.outputJar })
}
`;
  files[`${id}/bukkit/src/main/java/${dir}/bukkit/${Class}Bootstrap.java`] = `package ${pkg}.bukkit;

import co.xenastudios.core.loader.bukkit.BukkitBootstrap;

/** The main class: the core's Java shim, pointed at ${display}'s Kotlin entry point. */
public final class ${Class}Bootstrap extends BukkitBootstrap {
    @Override
    protected String entryPoint() {
        return "${pkg}.bukkit.${Class}Bukkit";
    }
}
`;
  files[`${id}/bukkit/src/main/kotlin/${dir}/bukkit/${Class}Bukkit.kt`] = `package ${pkg}.bukkit

import ${pkg}.${Class}
import co.xenastudios.core.bukkit.BukkitPlatform
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.scheduler.now
import co.xenastudios.core.loader.PluginEntry
import org.bukkit.plugin.java.JavaPlugin

/** ${display} on the Bukkit family: the shared plugin on [BukkitPlatform], loaded by the core's shim once the stdlib is visible. */
public class ${Class}Bukkit(private val plugin: JavaPlugin) : PluginEntry {
    private var platform: BukkitPlatform? = null
    private var ${id}: ${Class}? = null

    override fun enable() {
        val platform = BukkitPlatform.create(plugin)
        val ${id} = ${Class}(platform, platform.commands, platform.permissions)
        this.platform = platform
        this.${id} = ${id}
        // TODO: ${display}'s config, lang files, update checker (platform.checkUpdates) and bStats (platform.metrics).
        platform.scheduler.now(Where.Global) { ${id}.enable() }
    }

    override fun disable() {
        val platform = platform ?: return
        ${id}?.disable()
        platform.close()
        this.platform = null
        ${id} = null
    }
}
`;
  files[`${id}/bukkit/src/main/resources/plugin.yml`] = `name: ${display}
version: '\${version}'
main: ${pkg}.bukkit.${Class}Bootstrap
# Ignored before 1.13; stops 1.13+ from treating the plugin as legacy.
api-version: '1.13'
folia-supported: true
description: TODO
website: https://plugins.xenastudios.co/${id}/
authors: [Xena Studios]
# Spigot 1.16.5 (May 2021 builds on) and Paper download these; older servers ignore the key,
# and the shim downloads them instead.
libraries:\${libraries}
# No commands or permissions: the platform registers them at runtime, from the plugin's code.
`;
  files[`${id}/bukkit/src/main/resources/paper-plugin.yml`] = `# Paper and Folia from 1.19.3 read this instead of plugin.yml; Spigot and older Paper ignore it.
# The same plugin, with its libraries handed to Paper by the core's loader from the family's
# cache rather than resolved by Paper from plugin.yml's libraries: at every boot (DECISIONS.md).
name: ${display}
version: '\${version}'
main: ${pkg}.bukkit.${Class}Bootstrap
# The core's, relocated into the plugin's package with the rest of it.
loader: ${pkg}.core.loader.paper.PaperLibraryLoader
api-version: '1.19'
folia-supported: true
description: TODO
website: https://plugins.xenastudios.co/${id}/
authors: [Xena Studios]
`;
  files[`${id}/bukkit/boot-checks.txt`] = bootChecks("on any Bukkit-family server (scripts/boot-test.sh --checks)");
}

if (has("fabric")) {
  files[`${id}/fabric/build.gradle.kts`] = `import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// ${display} as a server-side Fabric mod, one jar per Minecraft line: a branch of
// core/platform-fabric's own build (its settings.gradle.kts puts this folder there), built with
// \`./gradlew -p core/platform-fabric :${id}:<version>:build\`. Packaged as every Xena mod is
// (xena.fabric-mod): its core relocated to ${pkg}.core, shrunk by R8 against its line in
// gradle/jar-budgets.txt, then remapped by Loom below 26.1.
plugins {
    id("dev.kikugie.loom-back-compat")
    kotlin("jvm")
    id("xena.fabric-mod")
}

xenaFabricMod {
    id = "${id}"
}

${modVersionLine}
base.archivesName = "${id}-fabric"

val requiredJava: JavaVersion = when {
    sc.current.parsed >= "26.1" -> JavaVersion.VERSION_25
    sc.current.parsed >= "1.20.5" -> JavaVersion.VERSION_21
    else -> JavaVersion.VERSION_17
}

repositories {
    mavenCentral()
}

dependencies {
    minecraft("com.mojang:minecraft:\${sc.current.version}")
    loomx.applyMojangMappings()
    modImplementation("net.fabricmc:fabric-loader:\${sc.properties["deps.fabric_loader"]}")
    modImplementation("net.fabricmc.fabric-api:fabric-api:\${sc.properties["deps.fabric_api"]}")
    modImplementation("net.fabricmc:fabric-language-kotlin:\${sc.properties["deps.flk"]}") {
        exclude(group = "net.fabricmc.fabric-api")
    }
    modImplementation("me.lucko:fabric-permissions-api:\${sc.properties["deps.permissions"]}") {
        exclude(group = "net.fabricmc.fabric-api")
    }
    include("me.lucko:fabric-permissions-api:\${sc.properties["deps.permissions"]}")

    val adapter = project(":\${sc.current.project}", configuration = "namedElements")
    implementation(adapter)
    implementation("co.xenastudios.core:core-jvm")
    implementation("co.xenastudios:${id}-common")
    "bundle"(adapter) { isTransitive = false }
    "bundle"("co.xenastudios:${id}-common")
    "bundle"("co.xenastudios.core:core-jvm")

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
    }
}

loom {
    runConfigs.all {
        runDirectory = file("run")
    }
}

tasks {
    processResources {
        val props = mapOf(
            "version" to project.version.toString(),
            "minecraft" to sc.properties["mod.mc_compat"],
            "loader" to sc.properties["mod.loader_compat"],
            "flk" to sc.properties["deps.flk"].substringBefore('+'),
        )
        inputs.properties(props)
        filesMatching("fabric.mod.json") { expand(props) }
    }
}
`;
  files[`${id}/fabric/src/main/kotlin/${dir}/fabric/${Class}Mod.kt`] = `package ${pkg}.fabric

import ${pkg}.${Class}
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.scheduler.now
import co.xenastudios.core.fabric.FabricPlatform
import net.fabricmc.api.ModInitializer
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents

/** ${display} as a server-side Fabric mod: the shared plugin on platform-fabric. */
public object ${Class}Mod : ModInitializer {
    override fun onInitialize() {
        val platform = FabricPlatform(${Class}.ID, ${Class}.NAME)
        val ${id} = ${Class}(platform, platform.commands, platform.permissions)
        // TODO: ${display}'s config, lang files and update checker (platform.checkUpdates).
        platform.scheduler.now(Where.Global) { ${id}.enable() }
        ServerLifecycleEvents.SERVER_STOPPING.register { _ -> ${id}.disable() }
    }
}
`;
  files[`${id}/fabric/src/main/resources/fabric.mod.json`] = JSON.stringify({
    schemaVersion: 1,
    id,
    version: "${version}",
    name: display,
    description: "TODO. Server-side: players install nothing.",
    authors: ["Xena Studios"],
    contact: {
      homepage: `https://plugins.xenastudios.co/${id}/`,
      sources: "https://github.com/xena-studios/plugins",
      issues: "https://github.com/xena-studios/plugins/issues",
    },
    license: "GPL-3.0-only",
    environment: "server",
    entrypoints: { main: [{ adapter: "kotlin", value: `${pkg}.fabric.${Class}Mod` }] },
    depends: { fabricloader: "${loader}", minecraft: "${minecraft}", "fabric-api": "*", "fabric-language-kotlin": ">=${flk}" },
  }, null, 2) + "\n";
  files[`${id}/fabric/boot-checks.txt`] = bootChecks("as a Fabric mod (scripts/boot-fabric.sh --checks)");
}

if (has("neoforge")) {
  files[`${id}/neoforge/build.gradle.kts`] = `import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// ${display} as a NeoForge mod, one jar per Minecraft line (core/platform-neoforge's nodes for
// the same versions, Forge 1.20.1's among them): a branch of that build, in the plugin's own
// folder, built with \`./gradlew -p core/platform-neoforge :${id}:<version>:build\`.
plugins {
    kotlin("jvm")
    // How every Xena mod is packaged (build-logic): the core bundled and relocated to ${display}'s
    // package, shrunk by R8 against the jar's line in gradle/jar-budgets.txt; the YAML parser
    // downloaded at startup (NeoForgeLibraries), pinned in gradle/library-pins.txt.
    id("xena.neoforge-mod")
}

xenaNeoForgeMod {
    id = "${id}"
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

${modVersionLine}
base.archivesName = if (forge) "${id}-forge" else "${id}-neoforge"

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
        register("${id}") {
            sourceSet(sourceSets.main.get())
        }
    }
}

dependencies {
    compileOnly(kotlin("stdlib"))
    // The stdlib on runServer's server, as Kotlin for Forge brings it to a real one.
    if (!forge) runtimeOnly("thedarkcolour:kotlinforforge-neoforge:\${sc.properties["deps.kff"]}")

    // The adapter for this version.
    val adapter = project(":\${sc.current.project}")
    implementation(adapter)
    implementation("co.xenastudios.core:core-jvm")
    implementation("co.xenastudios:${id}-common")
    "bundle"(adapter) { isTransitive = false }
    "bundle"("co.xenastudios:${id}-common")
    "bundle"("co.xenastudios.core:core-jvm")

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
        // Forge 1.20.1 deprecates vanilla's registries for its own, which are the same ones.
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
}
`;
  files[`${id}/neoforge/src/main/kotlin/${dir}/neoforge/${Class}Mod.kt`] = `package ${pkg}.neoforge

import ${pkg}.${Class}
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.scheduler.now
import co.xenastudios.core.neoforge.NeoForgePlatform
import net.neoforged.bus.api.EventPriority
import net.neoforged.fml.common.Mod
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.server.ServerStoppingEvent

/** ${display} as a server-side NeoForge (and Forge 1.20.1) mod: the shared plugin on platform-neoforge. */
@Mod(${Class}.ID)
public class ${Class}Mod {
    // NeoForge makes every mod at once, on several threads, before Minecraft is set up: the
    // plugin starts at common setup instead, on the main thread (NeoForgePlatform.whenSetUp).
    init {
        NeoForgePlatform.whenSetUp(${Class}.ID) { start() }
    }

    private fun start() {
        val platform = NeoForgePlatform(${Class}.ID, ${Class}.NAME)
        val ${id} = ${Class}(platform, platform.commands, platform.permissions)
        // TODO: ${display}'s config, lang files and update checker (platform.checkUpdates).
        platform.scheduler.now(Where.Global) { ${id}.enable() }
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, ServerStoppingEvent::class.java) { _ -> ${id}.disable() }
    }
}
`;
  const toml = (forge: boolean) => `modLoader = "javafml"
loaderVersion = "${forge ? "[47,)" : "[1,)"}"
license = "GPL-3.0-only"
issueTrackerURL = "https://github.com/xena-studios/plugins/issues"

[[mods]]
modId = "${id}"
version = "\${version}"
displayName = "${display}"
authors = "Xena Studios"
displayURL = "https://plugins.xenastudios.co/${id}/"
description = "TODO. Server-side: players install nothing."
${[[forge ? "forge" : "neoforge", "${loader}", ""], ["minecraft", "${minecraft}", ""], ["kotlinforforge", "${kff}", "# The Kotlin stdlib.\n"]].map(([mod, range, comment]) => `
${comment}[[dependencies.${id}]]
modId = "${mod}"
${forge ? "mandatory = true" : 'type = "required"'}
versionRange = "${range}"
ordering = "NONE"
side = "SERVER"`).join("\n")}
`;
  files[`${id}/neoforge/src/main/resources/META-INF/neoforge.mods.toml`] = toml(false);
  files[`${id}/neoforge/src/main/resources/META-INF/mods.toml`] = toml(true);
  files[`${id}/neoforge/boot-checks.txt`] = bootChecks("as a NeoForge mod (scripts/boot-neoforge.sh --checks)");
}

if (has("sponge")) {
  files[`${id}/sponge/build.gradle.kts`] = `// ${display} as a Sponge plugin, API 8 (SpongeVanilla 1.16.5) on, one jar for every API line:
// packaged as every Xena Sponge plugin is (xena.sponge-plugin), with the stdlib, the YAML parser
// and its core inside, relocated to ${pkg} and shrunk by R8 against its line in
// gradle/jar-budgets.txt.
plugins {
    id("xena.sponge-plugin")
}

${versionLine}
description = "${display} on Sponge, API 8 on."

xenaSpongePlugin {
    id = "${id}"
}

dependencies {
    implementation(project(":${id}:common"))
}

tasks.shadowJar {
    archiveFileName = "${display}-Sponge.jar"
}
`;
  files[`${id}/sponge/src/main/kotlin/${dir}/sponge/${Class}Sponge.kt`] = `package ${pkg}.sponge

import ${pkg}.${Class}
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.scheduler.now
import co.xenastudios.core.sponge.ServerStoppingEvent
import co.xenastudios.core.sponge.SpongeBootstrap
import co.xenastudios.core.sponge.SpongePlatform
import com.google.inject.Inject
import org.spongepowered.plugin.PluginContainer

/** ${display} as a Sponge plugin: the shared plugin on platform-sponge, made by Sponge as it constructs plugins. */
public class ${Class}Sponge @Inject constructor(container: PluginContainer) : SpongeBootstrap(container) {
    init {
        val platform = SpongePlatform(this, ${Class}.NAME, ${Class}.VERSION)
        val ${id} = ${Class}(platform, platform.commands, platform.permissions)
        // TODO: ${display}'s config, lang files and update checker (platform.checkUpdates).
        platform.scheduler.now(Where.Global) { ${id}.enable() }
        platform.events.subscribe(ServerStoppingEvent.TYPE) { ${id}.disable() }
    }
}
`;
  files[`${id}/sponge/src/main/resources/META-INF/sponge_plugins.json`] = JSON.stringify({
    loader: { name: "java_plain", version: "1.0" },
    license: "GPL-3.0-only",
    plugins: [{
      id,
      name: display,
      version: "${version}",
      entrypoint: `${pkg}.sponge.${Class}Sponge`,
      description: "TODO",
      links: {
        homepage: `https://plugins.xenastudios.co/${id}/`,
        source: "https://github.com/xena-studios/plugins",
        issues: "https://github.com/xena-studios/plugins/issues",
      },
      contributors: [{ name: "Xena Studios", description: "Author" }],
      dependencies: [{ id: "spongeapi", version: "[8.0.0,)", "load-order": "after", optional: false }],
    }],
  }, null, 2) + "\n";
  files[`${id}/sponge/boot-checks.txt`] = bootChecks("on SpongeVanilla (scripts/boot-sponge.sh --checks)");
}

if (has("minestom")) {
  files[`${id}/minestom/build.gradle.kts`] = `// ${display} as a Minestom library, co.xenastudios.${id}:${id}-minestom, which a Minestom server's
// program adds to its build and starts in a line (${Class}Minestom.start()): packaged as every Xena
// Minestom library is (xena.minestom-library), its core inside, relocated to ${pkg} and shrunk by
// R8 against its line in gradle/jar-budgets.txt; the stdlib and the YAML parser are its Maven
// dependencies.
plugins {
    id("xena.minestom-library")
}

${versionLine}
description = "${display} for Minestom servers: the plugin as a library a server's program starts in a line."

xenaMinestomLibrary {
    id = "${id}"
    entry = "${pkg}.minestom.${Class}Minestom"
}

dependencies {
    implementation(project(":${id}:common"))
}

tasks.shadowJar {
    archiveFileName = "${display}-Minestom.jar"
}
`;
  files[`${id}/minestom/src/main/kotlin/${dir}/minestom/${Class}Minestom.kt`] = `package ${pkg}.minestom

import ${pkg}.${Class}
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.scheduler.now
import co.xenastudios.core.minestom.MinestomPlatform
import co.xenastudios.core.minestom.ServerStoppingEvent
import java.nio.file.Path
import java.nio.file.Paths
import kotlin.concurrent.Volatile

/**
 * ${display} on Minestom: the shared plugin on platform-minestom, as a library the server's
 * program starts after \`MinecraftServer.init()\`, before \`server.start(...)\`:
 *
 *     ${Class}Minestom.start();
 *
 * It stops with the server.
 */
public object ${Class}Minestom {
    @Volatile
    private var platform: MinestomPlatform? = null

    /** Starts ${display}, its files in [folder]\`/${id}/\` (\`config/\` unless given). Again does nothing until [stop]. */
    @JvmStatic
    @JvmOverloads
    public fun start(folder: Path = Paths.get("config")) {
        synchronized(this) {
            if (platform?.isStopped == false) return
            val platform = MinestomPlatform(${Class}.ID, ${Class}.NAME, ${Class}.VERSION, ${Class}Minestom::class.java, folder)
            val ${id} = ${Class}(platform, platform.commands, platform.permissions)
            // TODO: ${display}'s config and lang files.
            platform.scheduler.now(Where.Global) { ${id}.enable() }
            platform.events.subscribe(ServerStoppingEvent.TYPE) { ${id}.disable() }
            this.platform = platform
        }
    }

    /** Stops ${display}, if it's started: it does so by itself as the server stops. */
    @JvmStatic
    public fun stop() {
        platform?.stop()
    }
}
`;
  files[`${id}/minestom/boot-checks.txt`] = bootChecks("in Minestom's test server (scripts/boot-minestom.sh --checks)");
}

if (has("hytale")) {
  files[`${id}/hytale/build.gradle.kts`] = `// ${display} as a Hytale plugin (experimental, not yet tried in-game): packaged as every Xena
// Hytale plugin is (xena.hytale-plugin), with the stdlib, the YAML parser and its core inside,
// relocated to ${pkg} and shrunk by R8 against its line in gradle/jar-budgets.txt.
plugins {
    id("xena.hytale-plugin")
}

${versionLine}
description = "${display} on Hytale (experimental)."

xenaHytalePlugin {
    id = "${id}"
}

dependencies {
    implementation(project(":${id}:common"))
}

tasks.shadowJar {
    archiveFileName = "${display}-Hytale.jar"
}
`;
  files[`${id}/hytale/src/main/kotlin/${dir}/hytale/${Class}Hytale.kt`] = `package ${pkg}.hytale

import ${pkg}.${Class}
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.common.scheduler.now
import co.xenastudios.core.hytale.HytaleBootstrap
import co.xenastudios.core.hytale.HytalePlatform
import co.xenastudios.core.hytale.ServerStoppingEvent
import com.hypixel.hytale.server.core.plugin.JavaPluginInit

/** ${display} as a Hytale plugin (experimental): the shared plugin on platform-hytale, which Hytale makes from manifest.json's Main. */
public class ${Class}Hytale(init: JavaPluginInit) : HytaleBootstrap(init) {
    override fun setup() {
        val platform = HytalePlatform(this, ${Class}.NAME, ${Class}.VERSION)
        val ${id} = ${Class}(platform, platform.commands, platform.permissions)
        // TODO: ${display}'s config and lang files.
        platform.scheduler.now(Where.Global) { ${id}.enable() }
        platform.events.subscribe(ServerStoppingEvent.TYPE) { ${id}.disable() }
    }
}
`;
  files[`${id}/hytale/src/main/resources/manifest.json`] = JSON.stringify({
    Group: "XenaStudios",
    Name: display,
    Version: "${version}",
    Description: "TODO. Experimental: not yet tried in-game.",
    Authors: [{ Name: "Xena Studios", Url: "https://plugins.xenastudios.co/" }],
    Website: `https://plugins.xenastudios.co/${id}/`,
    Main: `${pkg}.hytale.${Class}Hytale`,
    ServerVersion: "*",
  }, null, 2) + "\n";
  files[`${id}/hytale/boot-checks.txt`] = bootChecks("on Hytale's server (scripts/boot-hytale.sh --checks)");
}

// The proxies' adapters: the same plugin on the proxy, on the core loader's shims.
const proxy = (kind: "velocity" | "bungee") => {
  const Kind = kind === "velocity" ? "Velocity" : "Bungee";
  const api = kind === "velocity" ? "velocity.api" : "bungeecord.api";
  const bstats = kind === "velocity" ? "bstats.velocity" : "bstats.bungeecord";
  const java21 = kind === "velocity";
  const descriptor = kind === "velocity" ? "velocity-plugin.json" : "bungee.yml";
  files[`${id}/${kind}/build.gradle.kts`] = `plugins {
    id("xena.kotlin-jvm")
    id("xena.fetched-libraries")
    id("com.gradleup.shadow")
    // Shrinks ${display}-${Kind}.jar to build/r8/, against its line in gradle/jar-budgets.txt.
    id("xena.r8")
}

group = "co.xenastudios"
${versionLine}
description = "${display} on ${kind === "velocity" ? "Velocity" : "BungeeCord and Waterfall"}."
${java21 ? `
// Velocity's API is Java 21 class files, and the main class extends the shim, which is too, so the
// Java here compiles to 21; the Kotlin stays Java 8, as the core's.
tasks.withType<JavaCompile>().configureEach { options.release.set(21) }
// The two in one jar on purpose: Kotlin's check that they match would refuse it.
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile>().configureEach {
    jvmTargetValidationMode.set(org.jetbrains.kotlin.gradle.dsl.jvm.JvmTargetValidationMode.IGNORE)
}
for (name in listOf("compileClasspath", "runtimeClasspath", "testCompileClasspath", "testRuntimeClasspath")) {
    configurations.named(name) { attributes { attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 21) } }
}
` : ""}
// Shaded into the jar and relocated: ${display}, the core and the platform.
val shade = configurations.dependencyScope("shade")
val shadeClasspath = configurations.resolvable("shadeClasspath") {
    extendsFrom(shade.get())${java21 ? `
    attributes { attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 21) }` : ""}
}

dependencies {
    implementation(project(":${id}:common"))
    implementation(project(":core:platform-${kind}"))
    compileOnly(libs.${api})
    for (module in listOf(${shaded(`platform-${kind}`)})) {
        shade(project(module)) { isTransitive = false }
    }
    shade(project(":core:core-loader")) {
        isTransitive = false
        capabilities { requireFeature("${kind}") }
    }
    // bStats, relocated below: bStats refuses to run in its own package.
    shade(libs.${bstats})
    compileOnly(libs.${bstats})
    fetched(libs.kotlin.stdlib) { isTransitive = false }
    fetched(libs.snakeyaml.engine.kmp.jvm) {
        exclude(group = "org.jetbrains.kotlin")
        exclude(group = "org.jetbrains")
    }
}

tasks.processResources {
    val props = mapOf(
        "version" to project.version.toString(),${kind === "bungee" ? `
        "libraries" to fetchedCoordinates.get().joinToString("") { "\\n  - \$it" },` : ""}
    )
    inputs.properties(props)
    filesMatching("${descriptor}") { expand(props) }
}

tasks.shadowJar {
    archiveFileName = "${display}-${Kind}.jar"
    configurations = listOf(shadeClasspath.get())
    relocate("co.xenastudios.core", "${pkg}.core")
    relocate("org.bstats", "${pkg}.bstats")
    exclude("META-INF/*.kotlin_module", "META-INF/maven/**")
}

tasks.assemble { dependsOn(tasks.shadowJar) }

// What the proxy has beside the jar, for R8: its API and what's downloaded.
val proxyApi = configurations.dependencyScope("proxyApi")
val proxyApiClasspath = configurations.resolvable("proxyApiClasspath") {
    extendsFrom(proxyApi.get())${java21 ? `
    attributes { attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 21) }` : ""}
}
dependencies {
    "proxyApi"(libs.${api})
}

xenaR8 {
    libraries.from(configurations.named("fetchedJars"), proxyApiClasspath)
}
`;
  files[`${id}/${kind}/src/main/java/${dir}/${kind}/${Class}${Kind}Bootstrap.java`] = `package ${pkg}.${kind};

import co.xenastudios.core.loader.${kind}.${Kind}Bootstrap;

/** The main class: the core's Java shim for ${Kind === "Bungee" ? "BungeeCord" : Kind}, pointed at ${display}'s Kotlin entry point. */
public final class ${Class}${Kind}Bootstrap extends ${Kind}Bootstrap {
    @Override
    protected String entryPoint() {
        return "${pkg}.${kind}.${Class}${Kind}";
    }
}
`;
  files[`${id}/${kind}/src/main/kotlin/${dir}/${kind}/${Class}${Kind}.kt`] = `package ${pkg}.${kind}

import ${pkg}.${Class}
import co.xenastudios.core.${kind}.${Kind}Platform
import co.xenastudios.core.common.scheduler.Where
import co.xenastudios.core.loader.PluginEntry
import co.xenastudios.core.loader.${kind}.${Kind}Bootstrap

/** ${display} on the proxy: the shared plugin on platform-${kind}, loaded by the core's shim once the stdlib is there. */
public class ${Class}${Kind}(private val bootstrap: ${Kind}Bootstrap) : PluginEntry {
    private var platform: ${Kind}Platform? = null
    private var ${id}: ${Class}? = null

    override fun enable() {
        val platform = ${Kind}Platform.create(bootstrap)
        val ${id} = ${Class}(platform, platform.commands, platform.permissions)
        this.platform = platform
        this.${id} = ${id}
        // TODO: ${display}'s config, lang files, update checker and bStats.
        platform.scheduler.run(Where.Global) { ${id}.enable() }
    }

    override fun disable() {
        val platform = platform ?: return
        ${id}?.disable()
        platform.close()
        this.platform = null
        ${id} = null
    }
}
`;
  if (kind === "velocity") {
    files[`${id}/velocity/src/main/resources/velocity-plugin.json`] = JSON.stringify({
      id,
      name: display,
      version: "${version}",
      description: "TODO",
      url: `https://plugins.xenastudios.co/${id}/`,
      authors: ["Xena Studios"],
      dependencies: [],
      main: `${pkg}.velocity.${Class}VelocityBootstrap`,
    }, null, 2) + "\n";
  } else {
    files[`${id}/bungee/src/main/resources/bungee.yml`] = `name: ${display}
version: '\${version}'
main: ${pkg}.bungee.${Class}BungeeBootstrap
author: Xena Studios
description: TODO
# BungeeCord and Waterfall download these (2021 builds on); older proxies ignore the key, and the
# shim downloads them instead.
libraries:\${libraries}
# No commands: they're registered at runtime, from the plugin's code.
`;
  }
  files[`${id}/${kind}/boot-checks.txt`] = bootChecks(`on a proxy alone (scripts/boot-proxy.sh --checks)`);
};
if (has("velocity")) proxy("velocity");
if (has("bungee")) proxy("bungee");

const written: string[] = [];
for (const [file, text] of Object.entries(files)) {
  const target = path.join(ROOT, file);
  fs.mkdirSync(path.dirname(target), { recursive: true });
  // "wx" creates the file, or fails if it's there: nothing is overwritten.
  fs.writeFileSync(target, text, { flag: "wx" });
  written.push(file);
}

// The jars' size budgets (DECISIONS.md, jar budgets): a skeleton's size and some room, raised on
// purpose as it grows, with the reason beside the line. Every jar needs one, or its build fails.
const FABRIC_LINES = ["1.20.1", "1.21.11", "26.3"];
const NEOFORGE_LINES = ["1.20.1-forge", "1.21.1", "1.21.11", "26.3"];
const budgets: string[] = [];
const budget = (project: string, kib: number) => budgets.push(`${project} ${kib}`);
if (has("bukkit")) budget(`:${id}:bukkit`, 450);
if (has("fabric")) for (const l of FABRIC_LINES) budget(`:core:platform-fabric:${id}:${l}`, 400);
if (has("neoforge")) for (const l of NEOFORGE_LINES) budget(`:core:platform-neoforge:${id}:${l}`, 400);
if (has("sponge")) budget(`:${id}:sponge`, 800);
if (has("minestom")) budget(`:${id}:minestom`, 400);
if (has("hytale")) budget(`:${id}:hytale`, 800);
if (has("velocity")) budget(`:${id}:velocity`, 450);
if (has("bungee")) budget(`:${id}:bungee`, 450);
if (budgets.length) {
  fs.appendFileSync(path.join(ROOT, "gradle/jar-budgets.txt"),
    `# ${display} (${id}/, from scripts/new-rewrite-plugin.ts): a new plugin's start, raised on purpose as it grows.\n${budgets.join("\n")}\n`);
  written.push("gradle/jar-budgets.txt");
}

// The Fabric and NeoForge mods are branches of those builds: a branch for the plugin, its folder,
// and its common module from the root build.
const register = (build: string) => {
  const file = path.join(ROOT, `core/${build}/settings.gradle.kts`);
  let text = fs.readFileSync(file, "utf8");
  const edit = (pattern: RegExp, replace: (match: string) => string, what: string) => {
    if (!pattern.test(text)) fail(`core/${build}/settings.gradle.kts: couldn't find ${what}; add ${id} there by hand`);
    text = text.replace(pattern, replace);
  };
  // After the last branch("...") line.
  edit(/((?:^ *branch\("[a-z0-9]+"\)\n)(?![\s\S]*^ *branch\())/m, (m) => `${m}${m.match(/^ */)![0]}branch("${id}")\n`, "the branches");
  // The plugins whose adapter is in their own folder.
  edit(/(for \(plugin in listOf\()([^)]*)(\)\))/, (m) => m.replace(/\)\)$/, `, "${id}"))`), "the list of plugin folders");
  // After the last plugin's common module.
  edit(/(^ *substitute\(module\("co\.xenastudios:[a-z0-9]+-common"\)\)\.using\(project\(":[a-z0-9]+:common"\)\)\n)(?![\s\S]*substitute\(module\("co\.xenastudios:[a-z0-9]+-common)/m,
    (m) => `${m}${m.match(/^ */)![0]}substitute(module("co.xenastudios:${id}-common")).using(project(":${id}:common"))\n`, "the plugins' common modules");
  fs.writeFileSync(file, text);
  written.push(`core/${build}/settings.gradle.kts`);
};
if (has("fabric")) register("platform-fabric");
if (has("neoforge")) register("platform-neoforge");
console.log(`Wrote ${written.length} files for ${display}:\n  ${written.join("\n  ")}`);

const run = (args: string[]) => {
  console.log(`\n$ ./gradlew ${args.join(" ")}`);
  execFileSync(path.join(ROOT, "gradlew"), args, { cwd: ROOT, stdio: "inherit" });
};
const rootPlatforms = platforms.filter((p) => p !== "fabric" && p !== "neoforge");
if (build) {
  // The API's signatures are committed: write them first, so check has something to compare.
  // So are the server API members the core's adapters call only after a check: from the shrunk jars.
  const lists = [
    ...(has("bukkit") ? [`:${id}:bukkit:updateApiFloor`] : []),
    ...(["sponge", "minestom"] as const).filter(has).flatMap((p) => [`:${id}:${p}:updateApiFloor`, `:${id}:${p}:updateApiNewest`]),
  ];
  run([`:${id}:api:updateKotlinAbi`, ...lists]);
  run([`:${id}:api:build`, `:${id}:common:build`, ...rootPlatforms.map((p) => `:${id}:${p}:build`)]);
}
if (build && mods) {
  // The mods' own builds, each line's node.
  if (has("fabric")) run(["-p", "core/platform-fabric", ...FABRIC_LINES.map((l) => `:${id}:${l}:build`)]);
  if (has("neoforge")) run(["-p", "core/platform-neoforge", ...NEOFORGE_LINES.map((l) => `:${id}:${l}:build`)]);
}

console.log(`
${display} is set up${build ? " and builds" : ""}. What's left: the TODOs in the files above${platforms.length ? "" : ", and its adapters (--platforms)"}; its brand, docs, CHANGELOG, store page and release setup (CONTRIBUTING.md, "Adding a plugin"); its boots in .github/workflows/boot.yml.`);
