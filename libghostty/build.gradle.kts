// Ghostty terminal library (Zig). Not built by Gradle: the task runs the Makefile target,
// so the module shows up in Android Studio and can be run from the Gradle panel.
plugins {
    base
}

tasks.register<Exec>("zigBuild") {
    group = "build"
    description = "Builds libghostty_jni.so for every ABI (make jni-zig)."
    workingDir = layout.projectDirectory.dir("..").asFile
    commandLine("make", "jni-zig")
}

tasks.register<Exec>("zigFmtCheck") {
    group = "verification"
    description = "Checks Zig formatting (zig fmt --check)."
    workingDir = projectDir
    commandLine("zig", "fmt", "--check", "build.zig", "src")
}
