// xMoney as a Hytale plugin (experimental, not yet tried in-game): packaged as every Xena Hytale
// plugin is (xena.hytale-plugin), with the stdlib, the YAML parser and its core inside, relocated
// to co.xenastudios.xmoney and shrunk by R8 against its line in gradle/jar-budgets.txt
// (decisions/2026-11-29-xmoney-on-hytale.md).
plugins {
    id("xena.hytale-plugin")
}

// The plugin's version, the same as the Bukkit jar's (xmoney/bukkit/build.gradle.kts).
version = "2.0.0"
description = "xMoney on Hytale (experimental)."

xenaHytalePlugin {
    id = "xmoney"
}

dependencies {
    implementation(project(":xmoney:common"))
    // The JDBC drivers the core fetches when the database needs one (HytalePlatform.drivers):
    // Hytale ships none.
    onDemand(libs.sqlite.jdbc) { isTransitive = false }
    onDemand(libs.mysql.connector) { isTransitive = false }
    testImplementation(project(":core:core-testing"))
    testImplementation(libs.hytale.server)
}

tasks.shadowJar {
    archiveFileName = "xMoney-Hytale.jar"
}

// Hytale's classes log through its own java.util.logging manager, set before anything logs.
tasks.test {
    systemProperty("java.util.logging.manager", "com.hypixel.hytale.logger.backend.HytaleLogManager")
}
