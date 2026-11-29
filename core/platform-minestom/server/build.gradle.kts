// The Minestom server the boot tests run (scripts/boot-minestom.sh), never released: a program
// such as a server owner writes, with a flat instance, a console that reads commands from its
// standard input, a few of vanilla's commands for the real clients' scenarios, and every Xena
// plugin on its class path started in a line, as a server's own program would start them.
//
//   ./gradlew :core:platform-minestom:server:installServers
//
// writes build/servers/<Minecraft>/lib/: this program and what it runs on (Minestom's build for
// that Minecraft, the Kotlin stdlib and the YAML parser every Xena library depends on), once for
// the floor (1.21.11) and once for the newest build (decisions/2026-11-28-platform-minestom.md).
plugins {
    id("xena.kotlin-jvm")
}

description = "The Minestom server the boot tests run. Never released."

// Java 25 class files, compiled against Java 25's API, as Minestom is: its positions and much else
// are records, which Java 8's API doesn't have.
kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_25
        freeCompilerArgs.set(freeCompilerArgs.get().map { if (it.startsWith("-Xjdk-release=")) "-Xjdk-release=25" else it })
    }
}
tasks.withType<JavaCompile>().configureEach { options.release = 25 }

kotlin { explicitApi = null }

dependencies {
    compileOnly(libs.minestom)
    compileOnly(libs.slf4j.api)
    // What every Xena library's POM depends on, as the server owner's build would bring it.
    implementation(libs.snakeyaml.engine.kmp.jvm)
    runtimeOnly(libs.slf4j.simple)
}

// One class path per Minestom line: this program's, with that line's Minestom.
val lines = mapOf(
    libs.versions.minestom.asProvider().get().substringAfter('-') to libs.minestom,
    libs.versions.minestom.newest.get().substringAfter('-') to libs.minestom.newest,
)
val installs = lines.map { (minecraft, minestom) ->
    val scope = configurations.dependencyScope("minestom$minecraft".replace(".", "_"))
    val classpath = configurations.resolvable("minestom${minecraft.replace(".", "_")}Classpath") {
        extendsFrom(configurations.runtimeClasspath.get(), scope.get())
    }
    dependencies.add(scope.name, minestom)
    tasks.register<Sync>("installServer$minecraft".replace(".", "_")) {
        description = "The test server on Minestom's build for Minecraft $minecraft, in build/servers/$minecraft/lib/."
        from(tasks.jar)
        from(classpath)
        into(layout.buildDirectory.dir("servers/$minecraft/lib"))
    }
}
tasks.register("installServers") {
    group = "build"
    description = "The test server on each Minestom line the boot tests run, in build/servers/<Minecraft>/lib/."
    dependsOn(installs)
}
