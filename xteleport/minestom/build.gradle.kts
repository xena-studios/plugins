// xTeleport as a Minestom library, co.xenastudios.xteleport:xteleport-minestom, which a Minestom
// server's program adds to its build and starts in a line (XTeleportMinestom.start()): packaged
// as every Xena Minestom library is (xena.minestom-library), its core inside, relocated to
// co.xenastudios.xteleport and shrunk by R8 against its line in gradle/jar-budgets.txt; the stdlib
// and the YAML parser are its Maven dependencies.
plugins {
    id("xena.minestom-library")
    id("xena.fetched-libraries")
}

// The plugin's version, the same as the Bukkit jar's (xteleport/bukkit/build.gradle.kts).
version = "2.0.0"
description = "xTeleport for Minestom servers: the plugin as a library a server's program starts in a line."

xenaMinestomLibrary {
    id = "xteleport"
    entry = "co.xenastudios.xteleport.minestom.XTeleportMinestom"
}

dependencies {
    implementation(project(":xteleport:common"))
    // The JDBC drivers the core fetches when a database needs one (MinestomPlatform.drivers),
    // unless the program has one: Minestom ships none.
    onDemand(libs.sqlite.jdbc) { isTransitive = false }
    onDemand(libs.mysql.connector) { isTransitive = false }
}

tasks.shadowJar {
    archiveFileName = "xTeleport-Minestom.jar"
}
