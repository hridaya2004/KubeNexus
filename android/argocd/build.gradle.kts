// Argo CD as an on-demand module of a Play release, see settings.gradle.kts. It has no code of
// its own: it carries the full engine, which the `jni-go-play` CMake target puts in jniLibs.
plugins {
    alias(libs.plugins.android.dynamic.feature)
}

android {
    namespace = "dev.hridaya.kubenexus.argocd"
    compileSdk {
        version = release(libs.versions.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
        }
    }
    ndkVersion = libs.versions.ndk.get()

    defaultConfig {
        minSdk = libs.versions.minSdk.get().toInt()
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
    }
}

tasks.named { it.startsWith("merge") && it.endsWith("JniLibFolders") }.configureEach {
    dependsOn(":k8s-engine:bindAar")
}

dependencies {
    implementation(project(":app"))
}
