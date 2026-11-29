// xVanish as a Hytale plugin (experimental, not yet tried in-game): packaged as every Xena Hytale
// plugin is (xena.hytale-plugin), with the stdlib, the YAML parser and its core inside, relocated
// to co.xenastudios.xvanish and shrunk by R8 against its line in gradle/jar-budgets.txt
// (decisions/2026-11-29-xvanish-on-hytale.md).
plugins {
    id("xena.hytale-plugin")
}

// The plugin's version, the same as the Bukkit jar's (xvanish/bukkit/build.gradle.kts).
version = "1.0.0"
description = "xVanish on Hytale (experimental)."

xenaHytalePlugin {
    id = "xvanish"
}

dependencies {
    implementation(project(":xvanish:common"))
    // The JDBC drivers the core fetches for network mode's database (HytalePlatform.drivers).
    onDemand(libs.sqlite.jdbc) { isTransitive = false }
    onDemand(libs.mysql.connector) { isTransitive = false }
    testImplementation(project(":core:core-testing"))
    testImplementation(libs.hytale.server)
}

tasks.shadowJar {
    archiveFileName = "xVanish-Hytale.jar"
}

// Hytale's classes log through its own java.util.logging manager, set before anything logs.
tasks.test {
    systemProperty("java.util.logging.manager", "com.hypixel.hytale.logger.backend.HytaleLogManager")
}
