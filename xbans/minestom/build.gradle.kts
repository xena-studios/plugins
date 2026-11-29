// xBans as a Minestom library, co.xenastudios.xbans:xbans-minestom, which a Minestom server's
// program adds to its build and starts in a line (XBansMinestom.start()): packaged as every Xena
// Minestom library is (xena.minestom-library), its core inside, relocated to co.xenastudios.xbans
// and shrunk by R8 against its line in gradle/jar-budgets.txt; the stdlib and the YAML parser are
// its Maven dependencies.
plugins {
    id("xena.minestom-library")
    id("xena.fetched-libraries")
}

// The plugin's version, the same as the Bukkit jar's (xbans/bukkit/build.gradle.kts).
version = "2.0.0"
description = "xBans for Minestom servers: the plugin as a library a server's program starts in a line."

xenaMinestomLibrary {
    id = "xbans"
    entry = "co.xenastudios.xbans.minestom.XBansMinestom"
}

dependencies {
    implementation(project(":xbans:common"))
    // The JDBC drivers the core fetches when a database needs one (MinestomPlatform.drivers),
    // unless the program has one: Minestom ships none.
    onDemand(libs.sqlite.jdbc) { isTransitive = false }
    onDemand(libs.mysql.connector) { isTransitive = false }
    // /xbans import's local files, from a server the network moves off: LiteBans' H2 (each file
    // format needs its own H2) and AdvancedBan's HSQLDB, as on Bukkit.
    onDemand(libs.h2.format1) { isTransitive = false }
    onDemand(libs.h2.format2) { isTransitive = false }
    onDemand(libs.h2.format3) { isTransitive = false }
    onDemand(libs.hsqldb) { isTransitive = false }
}

tasks.shadowJar {
    archiveFileName = "xBans-Minestom.jar"
}
