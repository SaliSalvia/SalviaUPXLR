#!/usr/bin/env bash
set -euo pipefail

APK_PATH="${1:-}"
BUILD_VARIANT="${2:-release}"
if [[ -z "$APK_PATH" || ! -f "$APK_PATH" ]]; then
  echo "ERROR: pass the built APK path as the first argument." >&2
  exit 2
fi

case "$BUILD_VARIANT" in
  release)
    EXPECTED_PACKAGE="com.zhenxiang.superimage"
    EXPECTED_VERSION="1.3.5"
    ;;
  debug)
    EXPECTED_PACKAGE="com.zhenxiang.superimage.debug"
    EXPECTED_VERSION="1.3.5-DEBUG"
    ;;
  *)
    echo "ERROR: build variant must be 'release' or 'debug'." >&2
    exit 2
    ;;
esac

SDK_ROOT="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}}"
AAPT="$SDK_ROOT/build-tools/33.0.2/aapt"
if [[ ! -x "$AAPT" ]]; then
  echo "ERROR: aapt not found at $AAPT" >&2
  exit 2
fi

BADGING="$("$AAPT" dump badging "$APK_PATH")"

require_text() {
  local expected="$1"
  local description="$2"
  if ! grep -Fq "$expected" <<< "$BADGING"; then
    echo "ERROR: APK metadata mismatch: $description" >&2
    echo "$BADGING" >&2
    exit 1
  fi
  echo "OK: $description"
}

require_text "package: name='$EXPECTED_PACKAGE' versionCode='135' versionName='$EXPECTED_VERSION'" "$BUILD_VARIANT application ID and v1.3.5 version"
require_text "sdkVersion:'24'" "minimum Android SDK 24"
require_text "targetSdkVersion:'33'" "target Android SDK 33"

for abi in armeabi-v7a arm64-v8a; do
  if ! grep -Fq "'$abi'" <<< "$BADGING"; then
    echo "ERROR: missing native ABI $abi" >&2
    exit 1
  fi
  echo "OK: ABI $abi"
done

APK_ENTRIES="$(unzip -Z1 "$APK_PATH")"
for model in realesrgan-x2plus.mnn realesrgan-x4plus.mnn realesrgan-x4plus-anime.mnn; do
  if ! grep -Fxq "assets/$model" <<< "$APK_ENTRIES"; then
    echo "ERROR: missing bundled model asset: $model" >&2
    exit 1
  fi
  echo "OK: model asset $model"
done

for abi in armeabi-v7a arm64-v8a; do
  for library in librealesrgan.so libMNN_VK.so libMNN_CL.so; do
    entry="lib/$abi/$library"
    if ! grep -Fxq "$entry" <<< "$APK_ENTRIES"; then
      echo "ERROR: missing native library: $entry" >&2
      exit 1
    fi
    echo "OK: $entry"
  done
done

if [[ "$BUILD_VARIANT" == "debug" ]]; then
  APKSIGNER="$SDK_ROOT/build-tools/33.0.2/apksigner"
  if [[ ! -x "$APKSIGNER" ]]; then
    echo "ERROR: apksigner not found at $APKSIGNER" >&2
    exit 2
  fi
  "$APKSIGNER" verify --verbose "$APK_PATH"
  echo "OK: debug APK signature verified"
fi

echo "APK specification verification passed ($BUILD_VARIANT): $APK_PATH"
