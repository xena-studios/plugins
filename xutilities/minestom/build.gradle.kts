// xUtilities as a Minestom library, co.xenastudios.xutilities:xutilities-minestom, which a
// Minestom server's program adds to its build and starts in a line (XUtilitiesMinestom.start()):
// packaged as every Xena Minestom library is (xena.minestom-library), its core inside, relocated to
// co.xenastudios.xutilities and shrunk by R8 against its line in gradle/jar-budgets.txt; the stdlib
// and the YAML parser are its Maven dependencies.
plugins {
    id("xena.minestom-library")
}

// The plugin's version, the same as the Bukkit jar's (xutilities/bukkit/build.gradle.kts).
version = "3.0.0"
description = "xUtilities for Minestom servers: the plugin as a library a server's program starts in a line."

xenaMinestomLibrary {
    id = "xutilities"
    entry = "co.xenastudios.xutilities.minestom.XUtilitiesMinestom"
}

dependencies {
    implementation(project(":xutilities:common"))
}

tasks.shadowJar {
    archiveFileName = "xUtilities-Minestom.jar"
}
