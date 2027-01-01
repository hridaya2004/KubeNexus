#!/usr/bin/env bash
# Usage: verify_jni.sh NDK_HOME JNI_LIBS GO_AAR ABI...
ndk_home=$1 jni_libs=$2 aar=$3
shift 3
readelf=$(echo "$ndk_home"/toolchains/llvm/prebuilt/*/bin/llvm-readelf)
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
unzip -q "$aar" 'jni/*' -d "$tmp"
fail=0
for abi in "$@"; do
  libs=("$jni_libs/$abi/libghostty_jni.so" "$tmp/jni/$abi/libkubenexus_client.so")
  play=$jni_libs/../../play/jniLibs/$abi/libkubenexus_client.so
  [ -f "$play" ] && libs+=("$play")
  for so in "${libs[@]}"; do
    name=${so#$tmp/}
    if [ ! -f "$so" ]; then echo "missing: $name"; fail=1; continue; fi
    aligns=$("$readelf" -lW "$so" | awk '$1 == "LOAD" { print $NF }')
    if [ -z "$aligns" ]; then echo "alignment unreadable: $name"; fail=1; fi
    for align in $aligns; do
      if [ $((align)) -lt 16384 ]; then echo "aligned below 16 KB: $name"; fail=1; break; fi
    done
    if grep -q '__afl_' "$so"; then echo "contains afl++ (GPL-2.0): $name"; fail=1; fi
  done
done
[ $fail = 0 ] && echo "OK: $*"
