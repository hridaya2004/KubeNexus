import dev.detekt.gradle.extensions.DetektExtension
import org.jlleitschuh.gradle.ktlint.KtlintExtension

// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.dynamic.feature) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.androidx.baselineprofile) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.aboutLibraries) apply false
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt) apply false
}

allprojects {
    apply(plugin = "org.jlleitschuh.gradle.ktlint")

    configure<KtlintExtension> {
        version = rootProject.libs.versions.ktlint
    }
}

listOf(":app", ":core", ":data", ":domain", ":terminal").forEach { path ->
    project(path) {
        apply(plugin = "dev.detekt")

        configure<DetektExtension> {
            buildUponDefaultConfig = true
            parallel = true
            config.setFrom(rootProject.file("android/config/detekt.yml"))
            basePath = rootDir
            baseline = rootProject.file("android/config/detekt-baseline/$name.xml")
            ignoredVariants = listOf("release", "nonMinifiedRelease", "benchmarkRelease")
        }

        // The plain task has no type information, which half of the rules need.
        tasks.named("detekt") {
            enabled = false
            dependsOn(tasks.named { it in setOf("detektMain", "detektTest", "detektTestFixtures") })
        }
    }
}
