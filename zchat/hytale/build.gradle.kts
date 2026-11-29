// zChat as a Hytale plugin (experimental, not yet tried in-game): packaged as every Xena Hytale
// plugin is (xena.hytale-plugin), with the stdlib, the YAML parser and its core inside, relocated
// to co.xenastudios.zchat and shrunk by R8 against its line in gradle/jar-budgets.txt
// (decisions/2026-11-29-zchat-on-hytale.md).
plugins {
    id("xena.hytale-plugin")
}

// The plugin's version, the same as the Bukkit jar's (zchat/bukkit/build.gradle.kts).
version = "4.0.0"
description = "zChat on Hytale (experimental)."

xenaHytalePlugin {
    id = "zchat"
}

dependencies {
    implementation(project(":zchat:common"))
    testImplementation(project(":core:core-testing"))
    testImplementation(libs.hytale.server)
}

tasks.shadowJar {
    archiveFileName = "zChat-Hytale.jar"
}

// Hytale's classes log through its own java.util.logging manager, set before anything logs.
tasks.test {
    systemProperty("java.util.logging.manager", "com.hypixel.hytale.logger.backend.HytaleLogManager")
}
