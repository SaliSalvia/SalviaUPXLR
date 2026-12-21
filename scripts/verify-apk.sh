#!/usr/bin/env bash
# Check that an APK contains the native libraries, models and metadata we expect.
# Usage: scripts/verify-apk.sh <path-to-apk> [debug|release]
set -euo pipefail

APK="${1:?usage: verify-apk.sh <path-to-apk> [debug|release]}"
VARIANT="${2:-release}"
BUILD_TOOLS_VERSION="${BUILD_TOOLS_VERSION:-33.0.2}"
ANDROID_SDK_ROOT="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
AAPT="${AAPT:-${ANDROID_SDK_ROOT}/build-tools/${BUILD_TOOLS_VERSION}/aapt}"

fail() {
    echo "FAIL: $*" >&2
    exit 1
}

[ -f "$APK" ] || fail "APK not found: $APK"
[ -x "$AAPT" ] || fail "aapt not found at $AAPT. Set ANDROID_SDK_ROOT or AAPT."

BADGING="$("$AAPT" dump badging "$APK")"
PACKAGE_NAME="$(printf '%s\n' "$BADGING" | sed -n "s/^package: name='\([^']*\)'.*/\1/p")"
VERSION_CODE="$(printf '%s\n' "$BADGING" | sed -n "s/^package: name='[^']*' versionCode='\([^']*\)'.*/\1/p")"
VERSION_NAME="$(printf '%s\n' "$BADGING" | sed -n "s/^package: name='[^']*' versionCode='[^']*' versionName='\([^']*\)'.*/\1/p")"

echo "APK:        $APK"
echo "Package:    $PACKAGE_NAME"
echo "Version:    $VERSION_NAME ($VERSION_CODE)"

case "$VARIANT" in
    debug)
        [ "$PACKAGE_NAME" = "com.zhenxiang.superimage.debug" ] || fail "unexpected debug package id"
        ;;
    *)
        [ "$PACKAGE_NAME" = "com.zhenxiang.superimage" ] || fail "unexpected release package id"
        ;;
esac

[ "$VERSION_CODE" = "200" ] || fail "expected versionCode 200, got $VERSION_CODE"
case "$VERSION_NAME" in
    2.0.0*) ;;
    *) fail "expected versionName 2.0.0, got $VERSION_NAME" ;;
esac

printf '%s\n' "$BADGING" | grep -q "native-code: 'armeabi-v7a' 'arm64-v8a'" \
    || fail "expected armeabi-v7a and arm64-v8a ABIs"

CONTENTS="$(unzip -l "$APK")"
for ABI in arm64-v8a armeabi-v7a; do
    for LIB in librealesrgan.so libMNN.so libMNN_VK.so libMNN_CL.so; do
        printf '%s\n' "$CONTENTS" | grep -q "lib/$ABI/$LIB" || fail "missing lib/$ABI/$LIB"
    done
done

for MODEL in realesrgan-x2plus.mnn realesrgan-x4plus.mnn realesrgan-x4plus-anime.mnn; do
    printf '%s\n' "$CONTENTS" | grep -q "assets/$MODEL" || fail "missing assets/$MODEL"
done

printf '%s\n' "$CONTENTS" | grep -q "assets/changelog.txt" || fail "missing changelog asset"

echo "OK: APK matches the Salvia 2.0.0 spec"
