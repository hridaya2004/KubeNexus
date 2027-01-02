# Targets that build no native library. Kept out of the library stamps, so an edit here rebuilds nothing.
list(PREPEND GRADLE ${CMAKE_COMMAND} -E env ORG_GRADLE_PROJECT_nativeBuilt=true)

add_custom_target(verify-jni
  COMMAND ${SDK_ENV} ${CMAKE_SOURCE_DIR}/scripts/verify_jni.sh ${ANDROID_NDK_HOME} ${JNI_LIBS} ${GO_AAR} ${ABIS}
  USES_TERMINAL VERBATIM)

add_custom_target(notices
  COMMAND python3 scripts/generate_notices.py
  WORKING_DIRECTORY ${CMAKE_SOURCE_DIR} VERBATIM)

add_custom_target(licenses
  COMMAND ${GRADLE} :app:exportComplianceLibrariesRelease
          -PaboutLibraries.exportPath=${LICENSES_OUT}
  COMMAND scripts/summarize_licenses.sh ${LICENSES_OUT}
  WORKING_DIRECTORY ${CMAKE_SOURCE_DIR} USES_TERMINAL VERBATIM)

function(app name task)
  add_custom_target(${name}
    COMMAND ${GRADLE} ${task}
    WORKING_DIRECTORY ${CMAKE_SOURCE_DIR} USES_TERMINAL VERBATIM)
  add_dependencies(${name} jni-go jni-zig notices)
endfunction()

app(build-debug assembleDebug)
app(build-release assembleRelease)
app(build-bundle bundleRelease)
app(build-play-bundle "bundleRelease;-PplayRelease")
add_dependencies(build-play-bundle jni-go-play)
app(install-debug installDebug)
app(install-release installRelease)

set(KONSIST :app:testDebugUnitTest --tests *ArchitectureTest --tests *NamingTest)

add_custom_target(lint
  COMMAND go vet ./...
  COMMAND ${GRADLE} --continue lint ktlintCheck detekt ${KONSIST}
  WORKING_DIRECTORY ${CMAKE_SOURCE_DIR}/k8s-engine USES_TERMINAL VERBATIM)

add_custom_target(lint-go
  COMMAND go vet ./...
  WORKING_DIRECTORY ${CMAKE_SOURCE_DIR}/k8s-engine USES_TERMINAL VERBATIM)

function(gradle_lint name)
  add_custom_target(lint-${name}
    COMMAND ${GRADLE} ${ARGN}
    WORKING_DIRECTORY ${CMAKE_SOURCE_DIR} USES_TERMINAL VERBATIM)
endfunction()

gradle_lint(android lint)
gradle_lint(ktlint ktlintCheck)
gradle_lint(detekt detekt)
gradle_lint(konsist ${KONSIST})

add_custom_target(fmt
  COMMAND gofmt -w k8s-engine
  COMMAND zig fmt libghostty/build.zig libghostty/build.zig.zon
  COMMAND clang-format -i libghostty/src/ghostty_bridge.c
  COMMAND ${GRADLE} ktlintFormat
  WORKING_DIRECTORY ${CMAKE_SOURCE_DIR} VERBATIM)
