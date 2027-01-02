// Go engine. CMake builds it and rebuilds it only when its sources change; app builds run `bindAar`
// first, so they never package an old engine.
plugins {
    base
}

val repoRoot = layout.projectDirectory.dir("..")

tasks.register<Exec>("goTest") {
    group = "verification"
    description = "Runs the Go unit tests (go test ./...)."
    workingDir = projectDir
    commandLine("go", "test", "./...")
}

tasks.register<Exec>("goVet") {
    group = "verification"
    description = "Runs go vet ./..."
    workingDir = projectDir
    commandLine("go", "vet", "./...")
}

tasks.register<Exec>("bindAar") {
    group = "build"
    description = "Builds android/data/libs/kubenexus.aar with gomobile, and the Play engines for a Play release."
    workingDir = repoRoot.asFile
    val target = if (providers.gradleProperty("playRelease").isPresent) "jni-go-play" else "jni-go"
    commandLine("sh", "-c", "cmake -B build && cmake --build build --target $target")
    // Set where the libraries are already built: by the CMake app targets and by CI.
    val isNativeBuilt = providers.gradleProperty("nativeBuilt").isPresent
    onlyIf { !isNativeBuilt }
}
