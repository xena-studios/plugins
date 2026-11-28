// xTeleport as a Sponge plugin, API 8 (SpongeVanilla 1.16.5) on, one jar for every API line:
// packaged as every Xena Sponge plugin is (xena.sponge-plugin), with the stdlib, the YAML parser
// and its core inside, relocated to co.xenastudios.xteleport and shrunk by R8 against its line in
// gradle/jar-budgets.txt.
plugins {
    id("xena.sponge-plugin")
}

// The plugin's version, the same as the Bukkit jar's (xteleport/bukkit/build.gradle.kts).
version = "2.0.0"
description = "xTeleport on Sponge, API 8 on."

xenaSpongePlugin {
    id = "xteleport"
}

dependencies {
    implementation(project(":xteleport:common"))
    // The JDBC drivers the core fetches when a database needs one (SpongePlatform.drivers):
    // Sponge ships none.
    onDemand(libs.sqlite.jdbc) { isTransitive = false }
    onDemand(libs.mysql.connector) { isTransitive = false }
}

tasks.shadowJar {
    archiveFileName = "xTeleport-Sponge.jar"
}
