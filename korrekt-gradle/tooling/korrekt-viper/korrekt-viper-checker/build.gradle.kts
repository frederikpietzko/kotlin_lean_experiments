// Decides Viper problems with Silicon and Z3. Plain Kotlin: it never sees the compiler.
plugins {
    alias(libs.plugins.kotlin.jvm)
    `maven-publish`
}

dependencies {
    api(project(":korrekt-viper"))
    testImplementation(libs.junit)
    testRuntimeOnly(libs.junit.launcher)
}

tasks.test {
    useJUnitPlatform()
    // The tests run the real Silicon: the one in VIPER_HOME, or else the one that the checker fetches itself.
    inputs.property("viper", providers.environmentVariable("VIPER_HOME").orElse(""))
}
