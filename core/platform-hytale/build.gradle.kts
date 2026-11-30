import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("xena.kotlin-jvm")
}

group = "co.xenastudios.core"
description = "The rewrite's platform on Hytale (experimental): its Java 25 server API."

// Hytale's server runs on Java 25 and is Java 25 class files, so this module is too: the core
// below it stays Java 8, which Java 25 runs.
kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_25
        freeCompilerArgs.set(listOf("-Xjdk-release=25"))
    }
}
tasks.withType<JavaCompile>().configureEach { options.release.set(25) }

dependencies {
    api(project(":core:core-jvm"))
    // The server, which brings everything a plugin calls (its own Guava, Flogger, Netty): never
    // shipped, as its licence forbids (decisions/2026-11-28-platform-hytale.md).
    compileOnly(libs.hytale.server)
    // bStats (HytalePlatform.metrics), which each plugin's jar carries relocated (xena.hytale-plugin).
    compileOnly(libs.bstats.hytale)

    testImplementation(libs.hytale.server)
    testImplementation(project(":core:core-testing"))
}

// Hytale's classes log through its own java.util.logging manager, which must be set before
// anything logs, as its server does at start; the tests call into PermissionsModule's matcher.
tasks.test {
    systemProperty("java.util.logging.manager", "com.hypixel.hytale.logger.backend.HytaleLogManager")
}
