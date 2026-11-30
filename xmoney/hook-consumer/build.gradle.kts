// Never released. A Paper plugin that charges players through Vault's API, declared the way
// Paper plugins declare Vault (optional, loaded first, classes shared), so CI checks that a
// third-party Paper plugin finds xMoney standing in for Vault. Java 21 against the floor's
// Paper API; no core.
plugins {
    `java-library`
}

dependencies {
    compileOnly(libs.paper.api)
    compileOnly(libs.vaultunlocked.api) { isTransitive = false }
}

tasks.withType<JavaCompile>().configureEach {
    options.release = 21
    options.encoding = "UTF-8"
}
