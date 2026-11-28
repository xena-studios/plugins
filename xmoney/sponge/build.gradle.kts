// xMoney as a Sponge plugin, API 8 (SpongeVanilla 1.16.5) on, one jar for every API line:
// packaged as every Xena Sponge plugin is (xena.sponge-plugin), with the stdlib, the YAML parser
// and its core inside, relocated to co.xenastudios.xmoney and shrunk by R8 against its line in
// gradle/jar-budgets.txt.
plugins {
    id("xena.sponge-plugin")
}

// The plugin's version, the same as the Bukkit jar's (xmoney/bukkit/build.gradle.kts).
version = "2.0.0"
description = "xMoney on Sponge, API 8 on."

xenaSpongePlugin {
    id = "xmoney"
}

dependencies {
    implementation(project(":xmoney:common"))
    // The JDBC drivers the core fetches when the database needs one (SpongePlatform.drivers):
    // Sponge ships none.
    onDemand(libs.sqlite.jdbc) { isTransitive = false }
    onDemand(libs.mysql.connector) { isTransitive = false }
}

tasks.shadowJar {
    archiveFileName = "xMoney-Sponge.jar"
}
