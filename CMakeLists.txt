cmake_minimum_required(VERSION 3.20)
project(KubeNexus NONE)

# Configure and build with the default Makefile generator: Ninja re-runs commands it has no log entry for,
# which defeats the CI cache of the native libraries.
include(cmake/versions.cmake)

set(LICENSES_DIR legal/compliance CACHE STRING "Where the licences target writes its report")
cmake_path(ABSOLUTE_PATH LICENSES_DIR BASE_DIRECTORY ${CMAKE_SOURCE_DIR} NORMALIZE OUTPUT_VARIABLE LICENSES_OUT)

set(JNI_LIBS ${CMAKE_SOURCE_DIR}/android/app/src/main/jniLibs)
set(GO_AAR ${CMAKE_SOURCE_DIR}/android/data/libs/kubenexus.aar)
set(NDK_PROPS ${ANDROID_NDK_HOME}/source.properties)
set(STAMPS ${CMAKE_SOURCE_DIR}/build/native)
set(TOOLS ${CMAKE_SOURCE_DIR}/build/tools)
set(SDK_ENV ${CMAKE_COMMAND} -E env ANDROID_HOME=${ANDROID_HOME} ANDROID_NDK_HOME=${ANDROID_NDK_HOME})
set(GRADLE ${CMAKE_SOURCE_DIR}/gradlew -p ${CMAKE_SOURCE_DIR})
if(NOT EXISTS ${CMAKE_SOURCE_DIR}/local.properties)
  set(GRADLE ${SDK_ENV} ${GRADLE})
endif()

# In a Play release the app ships an engine without Argo CD, and the on-demand module the full one.
set(PLAY_AAR ${CMAKE_SOURCE_DIR}/build/play/kubenexus.aar)
set(PLAY_BASE_LIBS ${CMAKE_SOURCE_DIR}/android/app/src/play/jniLibs)
set(PLAY_ARGOCD_LIBS ${CMAKE_SOURCE_DIR}/android/argocd/src/main/jniLibs)

foreach(abi ${ABIS})
  list(APPEND ZIG_SO ${JNI_LIBS}/${abi}/libghostty_jni.so)
  list(APPEND PLAY_SO ${PLAY_BASE_LIBS}/${abi}/libkubenexus_client.so ${PLAY_ARGOCD_LIBS}/${abi}/libkubenexus_full.so)
endforeach()

# Content stamp of a library's sources. A changed stamp wipes the old one, so the library is rebuilt on any source
# change but not when CI restores it from cache (file mtimes are not reliable there).
function(native_stamp out lib tool salt)
  set(inputs CMakeLists.txt cmake/versions.cmake ${ARGN})
  execute_process(COMMAND ${tool} version OUTPUT_VARIABLE tool_version ERROR_QUIET)
  set(blob "${salt} ${tool_version}")
  foreach(input ${inputs})
    if(IS_DIRECTORY ${CMAKE_SOURCE_DIR}/${input})
      file(GLOB_RECURSE found CONFIGURE_DEPENDS ${CMAKE_SOURCE_DIR}/${input}/*)
      list(FILTER found EXCLUDE REGEX "_test\\.go$|/testdata/")
      list(SORT found)
    else()
      set(found ${CMAKE_SOURCE_DIR}/${input})
    endif()
    foreach(f ${found})
      file(SHA256 ${f} hash)
      string(APPEND blob "${f} ${hash}\n")
      set_property(DIRECTORY APPEND PROPERTY CMAKE_CONFIGURE_DEPENDS ${f})
    endforeach()
  endforeach()
  string(SHA256 digest "${blob}")
  set(stamp ${STAMPS}/${lib}/${digest})
  add_custom_command(OUTPUT ${stamp}
    COMMAND ${CMAKE_COMMAND} -E rm -rf ${STAMPS}/${lib}
    COMMAND ${CMAKE_COMMAND} -E make_directory ${STAMPS}/${lib}
    COMMAND ${CMAKE_COMMAND} -E touch ${stamp}
    VERBATIM)
  set(${out} ${stamp} PARENT_SCOPE)
endfunction()

add_custom_command(OUTPUT ${NDK_PROPS}
  COMMAND sh -c "yes | \"$0\" --install \"ndk;$1\" >/dev/null" ${ANDROID_HOME}/cmdline-tools/latest/bin/sdkmanager ${NDK_VERSION}
  VERBATIM)
add_custom_target(ndk DEPENDS ${NDK_PROPS})

native_stamp(GO_STAMP go go "${NDK_VERSION} ${MIN_SDK}"
  k8s-engine/go.mod k8s-engine/go.sum k8s-engine/pkg k8s-engine/scripts/rename_jni.sh)
set(GOMOBILE_BIND ${SDK_ENV} sh -c "PATH=\"$0:$PATH\" exec gomobile bind \"$@\"" ${TOOLS} -target android/arm64,android/amd64
    -androidapi ${MIN_SDK} -trimpath -ldflags=-extldflags=-Wl,-z,max-page-size=16384)
add_custom_command(OUTPUT ${GO_AAR}
  COMMAND go build -o ${TOOLS}/ golang.org/x/mobile/cmd/gomobile golang.org/x/mobile/cmd/gobind
  COMMAND ${GOMOBILE_BIND} -o ${GO_AAR} ./pkg/client ./pkg/argocd
  COMMAND ${SDK_ENV} ${CMAKE_SOURCE_DIR}/k8s-engine/scripts/rename_jni.sh ${GO_AAR} kubenexus_client
  DEPENDS ${GO_STAMP}
  WORKING_DIRECTORY ${CMAKE_SOURCE_DIR}/k8s-engine
  VERBATIM)
add_custom_target(jni-go DEPENDS ${GO_AAR})
add_dependencies(jni-go ndk)

add_custom_command(OUTPUT ${PLAY_SO}
  COMMAND ${CMAKE_COMMAND} -E make_directory ${CMAKE_SOURCE_DIR}/build/play
  COMMAND go build -o ${TOOLS}/ golang.org/x/mobile/cmd/gomobile golang.org/x/mobile/cmd/gobind
  COMMAND ${GOMOBILE_BIND} -o ${PLAY_AAR} ./pkg/client
  COMMAND ${CMAKE_SOURCE_DIR}/k8s-engine/scripts/extract_jni.sh ${PLAY_AAR} gojni ${PLAY_BASE_LIBS} kubenexus_client
  COMMAND ${CMAKE_SOURCE_DIR}/k8s-engine/scripts/extract_jni.sh ${GO_AAR} kubenexus_client ${PLAY_ARGOCD_LIBS} kubenexus_full
  DEPENDS ${GO_AAR}
  WORKING_DIRECTORY ${CMAKE_SOURCE_DIR}/k8s-engine
  VERBATIM)
add_custom_target(jni-go-play DEPENDS ${PLAY_SO})
add_dependencies(jni-go-play jni-go)

native_stamp(ZIG_STAMP zig zig "${NDK_VERSION} ${MIN_SDK}"
  libghostty/src libghostty/build.zig libghostty/build.zig.zon)
add_custom_command(OUTPUT ${ZIG_SO}
  COMMAND ${SDK_ENV} sh -c "zig build -Doptimize=ReleaseSmall -Dapi=$0 -Dsysroot=\"$(echo $1/toolchains/llvm/prebuilt/*/sysroot)\" --prefix $2"
          ${MIN_SDK} ${ANDROID_NDK_HOME} ${JNI_LIBS}
  COMMAND ${CMAKE_COMMAND} -E touch ${ZIG_SO}
  DEPENDS ${ZIG_STAMP}
  WORKING_DIRECTORY ${CMAKE_SOURCE_DIR}/libghostty
  VERBATIM)
add_custom_target(jni-zig DEPENDS ${ZIG_SO})
add_dependencies(jni-zig ndk)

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
