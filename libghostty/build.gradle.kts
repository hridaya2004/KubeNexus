// Ghostty terminal library (Zig). CMake builds it and rebuilds it only when its sources change; app
// builds run `zigBuild` first, so they never package an old library.
plugins {
    base
}

tasks.register<Exec>("zigBuild") {
    group = "build"
    description = "Builds libghostty_jni.so for every ABI (cmake target jni-zig)."
    workingDir = layout.projectDirectory.dir("..").asFile
    commandLine("sh", "-c", "cmake -B build && cmake --build build --target jni-zig")
    // Both run CMake in the same build tree.
    mustRunAfter(":k8s-engine:bindAar")
    // Set where the libraries are already built: by the CMake app targets and by CI.
    val isNativeBuilt = providers.gradleProperty("nativeBuilt").isPresent
    onlyIf { !isNativeBuilt }
}

tasks.register<Exec>("zigFmtCheck") {
    group = "verification"
    description = "Checks Zig formatting (zig fmt --check)."
    workingDir = projectDir
    commandLine("zig", "fmt", "--check", "build.zig", "src")
}
