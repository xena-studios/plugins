// xBans as a Hytale plugin (experimental, not yet tried in-game): packaged as every Xena Hytale
// plugin is (xena.hytale-plugin), with the stdlib, the YAML parser and its core inside, relocated
// to co.xenastudios.xbans and shrunk by R8 against its line in gradle/jar-budgets.txt
// (decisions/2026-11-29-xbans-on-hytale.md).
plugins {
    id("xena.hytale-plugin")
}

// The plugin's version, the same as the Bukkit jar's (xbans/bukkit/build.gradle.kts).
version = "2.0.0"
description = "xBans on Hytale (experimental)."

xenaHytalePlugin {
    id = "xbans"
}

dependencies {
    implementation(project(":xbans:common"))
    // The JDBC drivers the core fetches when a database needs one (HytalePlatform.drivers):
    // Hytale ships none.
    onDemand(libs.sqlite.jdbc) { isTransitive = false }
    onDemand(libs.mysql.connector) { isTransitive = false }
    // /xbans import's local files, from a Bukkit server a network moves off: LiteBans' H2 (each
    // file format needs its own H2) and AdvancedBan's HSQLDB, as on Bukkit.
    onDemand(libs.h2.format1) { isTransitive = false }
    onDemand(libs.h2.format2) { isTransitive = false }
    onDemand(libs.h2.format3) { isTransitive = false }
    onDemand(libs.hsqldb) { isTransitive = false }
    testImplementation(project(":core:core-testing"))
    testImplementation(libs.hytale.server)
}

tasks.shadowJar {
    archiveFileName = "xBans-Hytale.jar"
}

// Hytale's classes log through its own java.util.logging manager, set before anything logs.
tasks.test {
    systemProperty("java.util.logging.manager", "com.hypixel.hytale.logger.backend.HytaleLogManager")
}
