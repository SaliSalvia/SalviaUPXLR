#!/usr/bin/env bash
# Check that an APK contains the native libraries, models and metadata we expect.
# Usage: scripts/verify-apk.sh <path-to-apk> [debug|release]
set -euo pipefail

APK="${1:?usage: verify-apk.sh <path-to-apk> [debug|release]}"
VARIANT="${2:-release}"
BUILD_TOOLS_VERSION="${BUILD_TOOLS_VERSION:-36.0.0}"

fail() {
    echo "FAIL: $*" >&2
    exit 1
}

[ -f "$APK" ] || fail "APK not found: $APK"

# Find aapt in the SDK (preferred version first, then newest installed), then on PATH
AAPT="${AAPT:-}"
if [ -z "$AAPT" ]; then
    for SDK_ROOT in "${ANDROID_SDK_ROOT:-}" "${ANDROID_HOME:-}" "${ANDROID_SDK:-}" /usr/local/lib/android/sdk; do
        if [ -n "$SDK_ROOT" ] && [ -x "$SDK_ROOT/build-tools/$BUILD_TOOLS_VERSION/aapt" ]; then
            AAPT="$SDK_ROOT/build-tools/$BUILD_TOOLS_VERSION/aapt"
            break
        fi
    done
fi
if [ -z "$AAPT" ]; then
    for SDK_ROOT in "${ANDROID_SDK_ROOT:-}" "${ANDROID_HOME:-}" "${ANDROID_SDK:-}" /usr/local/lib/android/sdk; do
        if [ -n "$SDK_ROOT" ] && [ -d "$SDK_ROOT/build-tools" ]; then
            CANDIDATE="$(ls -1 "$SDK_ROOT/build-tools" 2>/dev/null | sort -V | tail -n 1 || true)"
            if [ -n "$CANDIDATE" ] && [ -x "$SDK_ROOT/build-tools/$CANDIDATE/aapt" ]; then
                AAPT="$SDK_ROOT/build-tools/$CANDIDATE/aapt"
                break
            fi
        fi
    done
fi
if [ -z "$AAPT" ] && command -v aapt > /dev/null 2>&1; then
    AAPT="$(command -v aapt)"
fi
[ -n "$AAPT" ] && [ -x "$AAPT" ] || fail "aapt not found. Set AAPT or ANDROID_SDK_ROOT."

BADGING="$("$AAPT" dump badging "$APK")"
echo "----- badging -----"
printf '%s\n' "$BADGING" | head -5
echo "-------------------"

PACKAGE_NAME="$(printf '%s\n' "$BADGING" | sed -n "s/^package: name='\([^']*\)'.*/\1/p")"
VERSION_CODE="$(printf '%s\n' "$BADGING" | sed -n "s/^package: name='[^']*' versionCode='\([^']*\)'.*/\1/p")"
VERSION_NAME="$(printf '%s\n' "$BADGING" | sed -n "s/^package: name='[^']*' versionCode='[^']*' versionName='\([^']*\)'.*/\1/p")"

echo "APK:        $APK"
echo "Package:    $PACKAGE_NAME"
echo "Version:    $VERSION_NAME ($VERSION_CODE)"

case "$VARIANT" in
    debug)
        [ "$PACKAGE_NAME" = "com.zhenxiang.superimage.debug" ] || fail "unexpected debug package id: $PACKAGE_NAME"
        ;;
    *)
        [ "$PACKAGE_NAME" = "com.zhenxiang.superimage" ] || fail "unexpected release package id: $PACKAGE_NAME"
        ;;
esac

[ "$VERSION_CODE" = "200" ] || fail "expected versionCode 200, got $VERSION_CODE"
case "$VERSION_NAME" in
    2.0.0*) ;;
    *) fail "expected versionName 2.0.0, got $VERSION_NAME" ;;
esac

for ABI in arm64-v8a armeabi-v7a; do
    printf '%s\n' "$BADGING" | grep -q "$ABI" || fail "native-code does not list $ABI"
done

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

echo "OK: APK matches the SalviaUPXLR 2.0.0 spec"
