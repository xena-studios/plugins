import java.time.Duration


plugins {
    id("xena.kmp")
    // xenaManifest, checkXenaManifest and checkTranslations (part of check): the reference the
    // site renders, from the same objects the plugin runs on.
    id("xena.manifest")
}

group = "co.xenastudios"
description = "xTeleport's logic, for every platform: its config, messages, teleports, homes, TPA, warps, the RTP search, imports and placeholders. Nothing from java.* or a platform."

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":xteleport:api"))
            api(project(":core:core-common"))
        }
        commonTest.dependencies {
            implementation(project(":core:core-testing"))
        }
        // Reading config.yml, lang/ and EssentialsX's files from disk, and the database over JDBC,
        // for the JVM platforms' adapters (Bukkit, Fabric).
        jvmMain.dependencies {
            api(project(":core:core-jvm"))
        }
        jvmTest.dependencies {
            // The store's and the migration's tests run on a real SQLite database.
            runtimeOnly(libs.sqlite.jdbc)
        }
    }
}

// Tests can't hang: a stuck one fails the build in minutes (today's Java xTeleport's could hold CI for 20).
tasks.withType<Test>().configureEach {
    timeout = Duration.ofMinutes(5)
}
tasks.withType<org.jetbrains.kotlin.gradle.targets.js.testing.KotlinJsTest>().configureEach {
    timeout = Duration.ofMinutes(5)
}

// docs/src/generated/xteleport/manifest.json: commands, permissions, config, messages,
// placeholders, events and the platform table, from XTeleportReference (its tests build the
// plugin on the fake platform).
xenaReference {
    pluginId = "xteleport"
    source = "co.xenastudios.xteleport.XTeleportReference"
    platform("paper", "Paper", "1.8.8", java = 8, since = "2.0.0")
    platform("folia", "Folia", "1.20.6", java = 21, since = "2.0.0")
    platform("spigot", "Spigot", "1.8.8", java = 8, since = "2.0.0")
    platform("fabric", "Fabric", "1.20.1", java = 17, since = "2.0.0")
    platform("neoforge", "NeoForge", "1.21.1", java = 21, since = "2.0.0")
    platform("forge", "Forge", "1.20.1", "1.20.1", java = 17, since = "2.0.0")
    // Sponge from API 8, SpongeVanilla 1.16.5: one jar for every API line.
    platform("sponge", "Sponge", "1.16.5", java = 8, since = "2.0.0")
    // Minestom, as a library its server's program starts: from its last 1.21.11 build, on Java 25.
    platform("minestom", "Minestom", "1.21.11", java = 25, since = "2.0.0", kind = "library")
    // Hytale (experimental, not yet tried in-game): its server from the 0.7.7 release, on Java 25.
    platform("hytale", "Hytale (experimental)", "0.7.7", java = 25, since = "2.0.0")
    platform("pumpkin", "Pumpkin", "latest", status = "planned")
}
