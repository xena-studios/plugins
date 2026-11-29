// xSample as a Minestom library on platform-minestom, never released: what CI starts in the test
// server (core/platform-minestom/server) on Minestom's floor and newest builds
// (scripts/boot-minestom.sh). Packaged as every Xena Minestom library is (xena.minestom-library):
// the core inside, relocated to xSample's package and shrunk by R8 against the jar's line in
// gradle/jar-budgets.txt; the stdlib and the YAML parser beside it.
plugins {
    id("xena.minestom-library")
}

version = "1.0.0"
description = "xSample as a Minestom library, on platform-minestom: boot-tested in the test server. Never released."

xenaMinestomLibrary {
    id = "xsample"
    entry = "co.xenastudios.xsample.minestom.XSampleMinestom"
}

dependencies {
    implementation(project(":core:core-testing:sample"))
}

tasks.shadowJar {
    archiveFileName = "XSample-Minestom.jar"
}
