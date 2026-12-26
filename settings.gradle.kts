pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "KubeNexus"
include(":app")
include(":core")
include(":domain")
include(":data")
include(":terminal")
include(":baselineprofile")
include(":k8s-engine")
include(":libghostty")

project(":app").projectDir = file("android/app")
project(":core").projectDir = file("android/core")
project(":domain").projectDir = file("android/domain")
project(":data").projectDir = file("android/data")
project(":terminal").projectDir = file("android/terminal")
project(":baselineprofile").projectDir = file("android/baselineprofile")

// `-PplayRelease` builds the bundle for Google Play, where Argo CD is a module installed on
// demand. Every other build has it built in.
if (providers.gradleProperty("playRelease").isPresent) {
    include(":argocd")
    project(":argocd").projectDir = file("android/argocd")
}
