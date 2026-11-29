// zChat as a Minestom library, co.xenastudios.zchat:zchat-minestom, which a Minestom server's
// program adds to its build and starts in a line (ZChatMinestom.start()): packaged as every Xena
// Minestom library is (xena.minestom-library), its core inside, relocated to co.xenastudios.zchat
// and shrunk by R8 against its line in gradle/jar-budgets.txt; the stdlib and the YAML parser are
// its Maven dependencies.
plugins {
    id("xena.minestom-library")
}

// The plugin's version, the same as the Bukkit jar's (zchat/bukkit/build.gradle.kts).
version = "4.0.0"
description = "zChat for Minestom servers: the plugin as a library a server's program starts in a line."

xenaMinestomLibrary {
    id = "zchat"
    entry = "co.xenastudios.zchat.minestom.ZChatMinestom"
}

dependencies {
    implementation(project(":zchat:common"))
}

tasks.shadowJar {
    archiveFileName = "zChat-Minestom.jar"
}
