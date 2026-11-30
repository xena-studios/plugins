plugins {
    `kotlin-dsl`
}

dependencies {
    implementation(plugin(libs.plugins.shadow))
    implementation(plugin(libs.plugins.run.paper))
    implementation(plugin(libs.plugins.maven.publish))
    implementation(plugin(libs.plugins.dokka))
    // The rewrite's Kotlin conventions (xena.kmp, xena.kotlin-jvm, xena.kmp-api).
    implementation(libs.kotlin.gradle.plugin)
    // Reads jars' class files: the floor check (ApiFloor) and the Maven API's.
    implementation(libs.asm.tree)
    // Kotlin's Gradle plugin compiles against these, newer than the 13.0 the stdlib asks for,
    // and the multiplatform extension's accessors (xena.kmp-api's kotlin { }) don't resolve
    // without them. The store plugins today's plugins used brought them along until 2026-11-29.
    compileOnly(libs.jetbrains.annotations)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.launcher)
}

tasks.test {
    useJUnitPlatform()
}

// Lets a precompiled script plugin apply a plugin from the version catalog.
fun plugin(plugin: Provider<PluginDependency>) =
    plugin.map { "${it.pluginId}:${it.pluginId}.gradle.plugin:${it.version}" }
