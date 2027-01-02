import com.android.build.api.variant.BuildConfigField
import com.mikepenz.aboutlibraries.plugin.DuplicateMode
import com.mikepenz.aboutlibraries.plugin.StrictMode

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.aboutLibraries)
    alias(libs.plugins.androidx.baselineprofile)
}

val playRelease = providers.gradleProperty("playRelease").isPresent

android {
    namespace = "dev.hridaya.kubenexus"
    compileSdk {
        version = release(libs.versions.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
        }
    }

    ndkVersion = libs.versions.ndk.get()

    defaultConfig {
        applicationId = "dev.hridaya.kubenexus"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 140
        versionName = "1.4.0"
        buildConfigField("boolean", "PLAY_RELEASE", "$playRelease")

        ndk {
            // Android 15+ runs only 64-bit apps, so these are the only ABIs the JNI bridges
            // are built for. Removing the filter would also pull in ABIs we do not compile.
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }

        // The release config exists only with a real keystore; without one the release build is
        // signed with the debug key below, so installRelease works locally. Such a build is for
        // local testing only, never for distribution.
        val keystorePath = project.findProperty("KEYSTORE_PATH") as? String
            ?: System.getenv("KEYSTORE_PATH")
        if (keystorePath != null && file(keystorePath).exists()) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = project.findProperty("KEYSTORE_PASSWORD") as? String
                    ?: System.getenv("KEYSTORE_PASSWORD") ?: ""
                keyAlias = project.findProperty("KEY_ALIAS") as? String
                    ?: System.getenv("KEY_ALIAS") ?: ""
                keyPassword = project.findProperty("KEY_PASSWORD") as? String
                    ?: System.getenv("KEY_PASSWORD") ?: ""
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            isDebuggable = true
            signingConfig = signingConfigs.getByName("debug")
            optimization {
                enable = false
            }
        }

        release {
            ndk {
                debugSymbolLevel = "FULL"
            }
            isDebuggable = false
            signingConfig =
                signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
            optimization {
                enable = true
            }
            proguardFiles("proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += listOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/LICENSE.txt",
                "/META-INF/LICENSE",
                "/META-INF/NOTICE.txt",
                "/META-INF/NOTICE",
                "/META-INF/*.version",
                "/META-INF/androidx.*",
                "**/*.kotlin_builtins",
                "**/*.kotlin_metadata",
            )
        }
        jniLibs {
            useLegacyPackaging = true
        }
    }

    if (playRelease) {
        dynamicFeatures += ":argocd"
        // Holds the engine without Argo CD, which replaces the full one in ../data/libs.
        sourceSets.getByName("main").jniLibs.directories.add("src/play/jniLibs")
    }

    testOptions {
        unitTests {
            isReturnDefaultValues = true
        }
    }
}

fun git(vararg args: String) = providers.exec {
    workingDir = rootDir
    commandLine("git", *args)
}.standardOutput.asText.map { it.trim() }

fun pinned(path: String, pattern: String) =
    providers.fileContents(rootProject.layout.projectDirectory.file(path)).asText.map {
        Regex(pattern).find(it)?.groupValues?.get(1) ?: error("$pattern not found in $path")
    }

// The architecture and naming tests read every module's sources, tests included.
tasks.withType<Test>().configureEach {
    inputs.files(fileTree("..") { include("*/src/**/*.kt") })
        .withPropertyName("checkedSources")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}

androidComponents {
    // The baseline profile plugin only clears isMinifyEnabled, which leaves this on, and a profile
    // recorded with R8's short names matches no other build.
    finalizeDsl { it.buildTypes.getByName("nonMinifiedRelease").optimization.enable = false }

    onVariants { variant ->
        mapOf(
            "APP_COMMIT_SHA" to git("rev-parse", "--short", "HEAD"),
            "GO_CORE_COMMIT_SHA" to git("log", "-1", "--format=%h", "--", "k8s-engine"),
            "LIBGHOSTTY_COMMIT_SHA" to pinned("libghostty/build.zig.zon", "ghostty-org/ghostty.*#([a-f0-9]{7})"),
            "CLIENT_GO_VERSION" to pinned("k8s-engine/go.mod", """k8s\.io/client-go v(\S+)"""),
            "ARGOCD_VERSION" to pinned("k8s-engine/go.mod", """argoproj/argo-cd/v3 v(\S+)"""),
        ).forEach { (name, value) ->
            variant.buildConfigFields?.put(name, value.map { BuildConfigField("String", "\"$it\"", null) })
        }
    }
}

// Gradle would package the app without a missing native library and still succeed.
val nativeLibs = listOf("arm64-v8a", "x86_64").flatMap { abi ->
    listOf("src/main/jniLibs/$abi/libghostty_jni.so") +
        if (playRelease) {
            listOf(
                "src/play/jniLibs/$abi/libkubenexus_client.so",
                "../argocd/src/main/jniLibs/$abi/libkubenexus_full.so",
            )
        } else {
            emptyList()
        }
}.map { file(it) }
val nativeTargets = if (playRelease) "jni-zig jni-go-play" else "jni-zig jni-go"
tasks.named { it.startsWith("merge") && it.endsWith("JniLibFolders") }.configureEach {
    dependsOn(":libghostty:zigBuild", ":k8s-engine:bindAar")
}
tasks.named { it.startsWith("merge") && it.endsWith("NativeLibs") }.configureEach {
    val libs = nativeLibs
    val targets = nativeTargets
    doFirst {
        val missing = libs.filterNot { it.exists() }
        check(missing.isEmpty()) { "Missing $missing. Run: cmake -B build && cmake --build build --target $targets" }
    }
}

composeCompiler {
    stabilityConfigurationFiles.add(rootProject.layout.projectDirectory.file("android/config/compose_stability.conf"))
}

// Gradle cannot see the vendored Zig tree or the Go modules, so android/config/ declares those
// components by hand. Add an entry there when a native dependency changes.
aboutLibraries {
    collect {
        configPath = file("../config")
        fetchRemoteLicense = false
        fetchRemoteFunding = false
    }

    export {
        prettyPrint = true
    }

    license {
        strictMode = StrictMode.FAIL

        allowedLicenses.addAll(
            "Apache-2.0",
            "MIT",
            "BSD-2-Clause",
            "BSD-3-Clause",
            "ISC",
            "0BSD",
            "Unlicense",
            "CC0-1.0",
            "OFL-1.1",
            "Zlib",
            "Public Domain",
            "mit-with-copyrights",
            "go-bsd-3-clause",
            "go-module-notices",
            "wuffs-mit",
            "zig-mit",
            "ASDKL",
            "PCSDKToS",
        )

        // Native components reference these by SPDX id and AboutLibraries pulls the canonical
        // text from spdx.org. MIT and BSD are the exception: those license bodies carry a
        // "<year> <owner>" placeholder, and both require the project's real copyright notice, so
        // config/licenses/ supplies them with the notices filled in. Only licenses a shipped
        // component actually uses are listed, so the licenses screen shows no stray texts.
        additionalLicenses.addAll(
            "Apache-2.0",
            "mit-with-copyrights",
            "go-bsd-3-clause",
            "go-module-notices",
            "wuffs-mit",
            "zig-mit",
        )
    }

    library {
        duplicationMode = DuplicateMode.MERGE
    }
}

dependencies {
    implementation(
        fileTree(
            mapOf(
                "dir" to "../data/libs",
                "include" to listOf("*.jar", "*.aar"),
                "exclude" to listOf("*-sources.jar"),
            ),
        ).builtBy(":k8s-engine:bindAar"),
    )

    // Sub-module dependencies
    implementation(project(":core"))
    implementation(project(":domain"))
    implementation(project(":data"))
    implementation(project(":terminal"))
    baselineProfile(project(":baselineprofile"))

    // Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.adaptive.navigation.suite)
    implementation(libs.androidx.compose.material3.adaptive.navigation3)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.glance.appwidget)
    constraints {
        // Glance asks for 2.7.1, whose keep rules let R8 break it: widgets would never load.
        implementation(libs.androidx.work.runtime)
    }

    // Core / Lifecycle
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // Coroutines
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.aboutlibraries.core)
    implementation(libs.aboutlibraries.compose.m3)

    implementation(libs.play.app.update)
    implementation(libs.play.app.update.ktx)
    implementation(libs.play.feature.delivery)
    implementation(libs.play.feature.delivery.ktx)

    // Hilt (app still needs @HiltAndroidApp processor)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    constraints {
        // Workaround for Hilt lagging behind Kotlin, remove once fixed: https://github.com/google/dagger/issues/5415
        ksp(libs.kotlin.metadata.jvm)
    }
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)

    testImplementation(testFixtures(project(":core")))
    testImplementation(testFixtures(project(":domain")))
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.json)
    testImplementation(libs.konsist)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.leakcanary)
}
