# Pinned toolchain versions. Included by CMakeLists.txt; `cmake -P cmake/versions.cmake` prints them as key=value.
set(ROOT ${CMAKE_CURRENT_LIST_DIR}/..)

function(pinned file pattern out)
  file(READ ${ROOT}/${file} text)
  string(REGEX MATCH "${pattern}" _ "\n${text}")
  if("${CMAKE_MATCH_1}" STREQUAL "")
    message(FATAL_ERROR "No ${out} found in ${file}")
  endif()
  set(${out} "${CMAKE_MATCH_1}" PARENT_SCOPE)
endfunction()

pinned(gradle/libs.versions.toml "\nndk *= *\"([^\"]*)\"" NDK_VERSION)
pinned(gradle/libs.versions.toml "\nminSdk *= *\"([^\"]*)\"" MIN_SDK)
pinned(libghostty/build.zig.zon "minimum_zig_version = \"([^\"]*)\"" ZIG_VERSION)
pinned(gradle/gradle-daemon-jvm.properties "\ntoolchainVersion=([^\n\r]*)" JAVA_VERSION)

if(NOT DEFINED ENV{ANDROID_HOME})
  set(ENV{ANDROID_HOME} $ENV{HOME}/Android/Sdk)
endif()
set(ANDROID_HOME $ENV{ANDROID_HOME})
set(ANDROID_NDK_HOME ${ANDROID_HOME}/ndk/${NDK_VERSION})
set(ABIS arm64-v8a x86_64)

if(CMAKE_SCRIPT_MODE_FILE STREQUAL CMAKE_CURRENT_LIST_FILE)
  list(JOIN ABIS " " abis)
  foreach(line ndk=${NDK_VERSION} min_sdk=${MIN_SDK} zig=${ZIG_VERSION}
               java=${JAVA_VERSION} abis=${abis})
    execute_process(COMMAND ${CMAKE_COMMAND} -E echo ${line})
  endforeach()
endif()
