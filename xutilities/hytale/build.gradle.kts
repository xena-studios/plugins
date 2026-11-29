// xUtilities as a Hytale plugin (experimental, not yet tried in-game): packaged as every Xena
// Hytale plugin is (xena.hytale-plugin), with the stdlib, the YAML parser and its core inside,
// relocated to co.xenastudios.xutilities and shrunk by R8 against its line in
// gradle/jar-budgets.txt (decisions/2026-11-29-xutilities-on-hytale.md).
plugins {
    id("xena.hytale-plugin")
}

// The plugin's version, the same as the Bukkit jar's (xutilities/bukkit/build.gradle.kts).
version = "3.0.0"
description = "xUtilities on Hytale (experimental)."

xenaHytalePlugin {
    id = "xutilities"
}

dependencies {
    implementation(project(":xutilities:common"))
}

tasks.shadowJar {
    archiveFileName = "xUtilities-Hytale.jar"
}

dependencies {
    testImplementation(project(":core:core-testing"))
    testImplementation(libs.hytale.server)
}

// Hytale's classes log through its own java.util.logging manager, set before anything logs.
tasks.test {
    systemProperty("java.util.logging.manager", "com.hypixel.hytale.logger.backend.HytaleLogManager")
}
