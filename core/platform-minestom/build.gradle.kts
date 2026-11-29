plugins {
    id("xena.kotlin-jvm")
}

group = "co.xenastudios.core"
description = "The rewrite's platform on Minestom: each plugin a library the server's own program starts."

// Java 25 class files, compiled against Java 25's API, as Minestom is: its positions and much else
// are records, which Java 8's API doesn't have. The core under it stays Java 8, which Java 25 runs.
kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_25
        freeCompilerArgs.set(freeCompilerArgs.get().map { if (it.startsWith("-Xjdk-release=")) "-Xjdk-release=25" else it })
    }
}
tasks.withType<JavaCompile>().configureEach { options.release = 25 }

dependencies {
    api(project(":core:core-jvm"))
    // The server's program brings Minestom, and with it Adventure and SLF4J. Compiled against the
    // floor, the last 1.21.11 build, so nothing newer is called (xena.minestom-library checks the
    // shrunk jars against the newest build too).
    compileOnly(libs.minestom)
    // What Minestom logs through, which it has only at runtime: the plugin's console lines go there too.
    compileOnly(libs.slf4j.api)

    testImplementation(libs.minestom)
    testImplementation(project(":core:core-testing"))
}
