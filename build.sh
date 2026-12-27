#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
BUILD_TYPE="${BUILD_TYPE:-debug}"

case "$BUILD_TYPE" in
  debug)
    TASK=":app:assembleDebug"
    ;;
  release)
    : "${RELEASE_KEYSTORE:?Set RELEASE_KEYSTORE to your private release keystore path}"
    : "${RELEASE_STORE_PASSWORD:?Set RELEASE_STORE_PASSWORD}"
    : "${RELEASE_KEY_ALIAS:?Set RELEASE_KEY_ALIAS}"
    : "${RELEASE_KEY_PASSWORD:?Set RELEASE_KEY_PASSWORD}"
    if [ ! -f "$RELEASE_KEYSTORE" ]; then
      echo "RELEASE_KEYSTORE does not exist: $RELEASE_KEYSTORE" >&2
      exit 1
    fi
    TASK=":app:assembleRelease"
    ;;
  *)
    echo "BUILD_TYPE must be debug or release." >&2
    exit 1
    ;;
esac

if ! command -v gradle >/dev/null 2>&1; then
  echo "Gradle is required. Install Gradle 8.9 or newer and ensure it is on PATH." >&2
  exit 1
fi
if ! command -v java >/dev/null 2>&1; then
  echo "A JDK 17 or newer is required." >&2
  exit 1
fi

cd "$ROOT"
gradle --no-daemon "$TASK"

if [ "$BUILD_TYPE" = "debug" ]; then
  echo "APK: $ROOT/app/build/outputs/apk/debug/app-debug.apk"
else
  echo "APK: $ROOT/app/build/outputs/apk/release/app-release.apk"
fi
