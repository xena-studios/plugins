// xVote as a Minestom library, co.xenastudios.xvote:xvote-minestom, which a Minestom server's
// program adds to its build and starts in a line (XVoteMinestom.start()): packaged as every Xena
// Minestom library is (xena.minestom-library), its core inside, relocated to co.xenastudios.xvote
// and shrunk by R8 against its line in gradle/jar-budgets.txt; the stdlib and the YAML parser are
// its Maven dependencies.
plugins {
    id("xena.minestom-library")
    id("xena.fetched-libraries")
}

// The plugin's version, the same as the Bukkit jar's (xvote/bukkit/build.gradle.kts).
version = "2.0.0"
description = "xVote for Minestom servers: the plugin as a library a server's program starts in a line."

xenaMinestomLibrary {
    id = "xvote"
    entry = "co.xenastudios.xvote.minestom.XVoteMinestom"
}

dependencies {
    implementation(project(":xvote:common"))
    // The JDBC drivers the core fetches when a database needs one (MinestomPlatform.drivers),
    // unless the program has one: Minestom ships none.
    onDemand(libs.sqlite.jdbc) { isTransitive = false }
    onDemand(libs.mysql.connector) { isTransitive = false }
}

tasks.shadowJar {
    archiveFileName = "xVote-Minestom.jar"
}
