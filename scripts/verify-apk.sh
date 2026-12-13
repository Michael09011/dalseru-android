#!/usr/bin/env bash
set -euo pipefail
apk="${1:?pass APK path}"
build_tools="${ANDROID_HOME:?}/build-tools/${ANDROID_BUILD_TOOLS_VERSION:-37.0.0}"
"$build_tools/apksigner" verify --verbose --print-certs "$apk"
"$build_tools/aapt2" dump badging "$apk"
unzip -Z1 "$apk" | grep '^lib/arm64-v8a/.*\.so$'
sha256sum "$apk"
