plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlinx.kover)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":domain:domain-model"))
    implementation(libs.gson)
    testImplementation(libs.junit)
}
