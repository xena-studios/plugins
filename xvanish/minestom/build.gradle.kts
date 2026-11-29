// xVanish as a Minestom library, co.xenastudios.xvanish:xvanish-minestom, which a Minestom
// server's program adds to its build and starts in a line (XVanishMinestom.start()): packaged as
// every Xena Minestom library is (xena.minestom-library), its core inside, relocated to
// co.xenastudios.xvanish and shrunk by R8 against its line in gradle/jar-budgets.txt; the stdlib
// and the YAML parser are its Maven dependencies.
plugins {
    id("xena.minestom-library")
    id("xena.fetched-libraries")
}

// The plugin's version, the same as the Bukkit jar's (xvanish/bukkit/build.gradle.kts).
version = "1.0.0"
description = "xVanish for Minestom servers: the plugin as a library a server's program starts in a line."

xenaMinestomLibrary {
    id = "xvanish"
    entry = "co.xenastudios.xvanish.minestom.XVanishMinestom"
}

dependencies {
    implementation(project(":xvanish:common"))
    // The JDBC drivers the core fetches when network mode's database needs one
    // (MinestomPlatform.drivers), unless the program has one: Minestom ships none.
    onDemand(libs.sqlite.jdbc) { isTransitive = false }
    onDemand(libs.mysql.connector) { isTransitive = false }
}

tasks.shadowJar {
    archiveFileName = "xVanish-Minestom.jar"
}
