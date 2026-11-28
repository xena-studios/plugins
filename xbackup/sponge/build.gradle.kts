// xBackup as a Sponge plugin, API 8 (SpongeVanilla 1.16.5) on, one jar for every API line:
// packaged as every Xena Sponge plugin is (xena.sponge-plugin), with the stdlib, the YAML parser
// and its core inside, relocated to co.xenastudios.xbackup and shrunk by R8 against its line in
// gradle/jar-budgets.txt.
plugins {
    id("xena.sponge-plugin")
}

// The plugin's version, the same as the Bukkit jar's (xbackup/bukkit/build.gradle.kts).
version = "2.0.0"
description = "xBackup on Sponge, API 8 on."

xenaSpongePlugin {
    id = "xbackup"
}

dependencies {
    implementation(project(":xbackup:common"))
    // The JDBC drivers the core fetches when a database needs one (SpongePlatform.drivers):
    // Sponge ships none.
    onDemand(libs.sqlite.jdbc) { isTransitive = false }
}

tasks.shadowJar {
    archiveFileName = "xBackup-Sponge.jar"
}
