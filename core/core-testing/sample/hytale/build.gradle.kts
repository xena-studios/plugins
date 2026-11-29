// xSample as a Hytale plugin on platform-hytale, never released: what CI boots on Hytale's server
// (scripts/boot-hytale.sh). Packaged as every Xena Hytale plugin is (xena.hytale-plugin): the
// stdlib, the YAML parser and the core inside, relocated to xSample's package and shrunk by R8
// against the jar's line in gradle/jar-budgets.txt.
plugins {
    id("xena.hytale-plugin")
}

version = "1.0.0"
description = "xSample as a Hytale plugin, on platform-hytale: boot-tested on Hytale's server. Never released."

xenaHytalePlugin {
    id = "xsample"
}

dependencies {
    implementation(project(":core:core-testing:sample"))
    // The JDBC drivers the core fetches when a database needs one (HytalePlatform.drivers).
    onDemand(libs.sqlite.jdbc) { isTransitive = false }
    onDemand(libs.mysql.connector) { isTransitive = false }
}

tasks.shadowJar {
    archiveFileName = "XSample-Hytale.jar"
}
