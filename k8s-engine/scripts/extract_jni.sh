#!/usr/bin/env bash
# Usage: extract_jni.sh AAR LIB_NAME JNI_LIBS NEW_NAME
# Copies lib<LIB_NAME>.so of every ABI in AAR to JNI_LIBS/<abi>/lib<NEW_NAME>.so.
set -euo pipefail

tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
unzip -q "$1" "jni/*/lib$2.so" -d "$tmp"
for so in "$tmp"/jni/*/"lib$2.so"; do
    install -D -m 644 "$so" "$3/$(basename "$(dirname "$so")")/lib$4.so"
done
