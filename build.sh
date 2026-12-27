#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-/usr/lib/android-sdk}}"
PLATFORM="${ANDROID_PLATFORM:-android-23}"
BUILD_TYPE="${BUILD_TYPE:-debug}"
case "$BUILD_TYPE" in
  debug|release) ;;
  *) echo "BUILD_TYPE must be debug or release." >&2; exit 1 ;;
esac
ANDROID_JAR="$SDK/platforms/$PLATFORM/android.jar"
TOOLS="$SDK/build-tools/debian"
JAVA_HOME="${JAVA_HOME:-}"
JAVA="$JAVA_HOME/bin/java"
JAVAC="$JAVA_HOME/bin/javac"
OUT="$ROOT/build/outputs/apk/$BUILD_TYPE/app-$BUILD_TYPE.apk"
mkdir -p "$ROOT/build/classes" "$ROOT/build/retro" "$ROOT/build/dex" "$ROOT/build/tools" "$(dirname "$OUT")"
if [ ! -x "$JAVA" ] || [ ! -x "$JAVAC" ]; then
  echo "Set JAVA_HOME to a JDK 8 installation (Retrolambda and dx require Java 8 bytecode tooling)." >&2
  exit 1
fi
if ! "$JAVA" -version 2>&1 | grep -q 'version "1\.8'; then
  echo "JDK 8 is required. Set JAVA_HOME to a Java 8 installation." >&2
  exit 1
fi
if [ ! -f "$ANDROID_JAR" ]; then
  echo "Missing Android platform jar: $ANDROID_JAR" >&2
  echo "Install an Android SDK platform and set ANDROID_SDK_ROOT." >&2
  exit 1
fi
if [ ! -x "$TOOLS/aapt" ] || [ ! -x "$TOOLS/apksigner" ] || [ ! -x "$TOOLS/zipalign" ]; then
  echo "Android aapt, apksigner, and zipalign are required under $TOOLS." >&2
  exit 1
fi
DX="$ROOT/build/tools/dx-1.7.jar"
RETROLAMBDA="$ROOT/build/tools/retrolambda-2.5.7.jar"
if [ ! -f "$DX" ]; then
  curl -fsSL https://repo.maven.apache.org/maven2/com/google/android/tools/dx/1.7/dx-1.7.jar -o "$DX"
fi
if [ ! -f "$RETROLAMBDA" ]; then
  curl -fsSL https://repo.maven.apache.org/maven2/net/orfjackal/retrolambda/retrolambda/2.5.7/retrolambda-2.5.7.jar -o "$RETROLAMBDA"
fi
find "$ROOT/build/classes" -type f -delete
"$JAVAC" -encoding UTF-8 -source 8 -target 8 -classpath "$ANDROID_JAR" -d "$ROOT/build/classes" \
  $(find "$ROOT/app/src/main/java" -name '*.java' -print)
find "$ROOT/build/retro" -type f -delete
"$JAVA" -Dretrolambda.bytecodeVersion=50 -Dretrolambda.inputDir="$ROOT/build/classes" \
  -Dretrolambda.outputDir="$ROOT/build/retro" \
  -Dretrolambda.classpath="$ROOT/build/classes:$ANDROID_JAR" -jar "$RETROLAMBDA"
"$TOOLS/aapt" package -f -M "$ROOT/app/src/main/AndroidManifest.xml" -I "$ANDROID_JAR" \
  --min-sdk-version 24 --target-sdk-version 28 --version-code 1 --version-name 1.0 \
  -F "$ROOT/build/resources.ap_"
find "$ROOT/build/dex" -type f -delete
"$JAVA" -cp "$DX" com.android.dx.command.Main --dex --output="$ROOT/build/dex/classes.dex" "$ROOT/build/retro"
cp "$ROOT/build/resources.ap_" "$ROOT/build/unsigned.apk"
cp "$ROOT/build/dex/classes.dex" "$ROOT/build/classes.dex"
(cd "$ROOT/build" && "$TOOLS/aapt" add "$ROOT/build/unsigned.apk" classes.dex >/dev/null)
"$TOOLS/zipalign" -f 4 "$ROOT/build/unsigned.apk" "$ROOT/build/aligned.apk"

if [ "$BUILD_TYPE" = "debug" ]; then
  KEYSTORE="$ROOT/build/debug.keystore"
  if [ ! -f "$KEYSTORE" ]; then
    keytool -genkeypair -keystore "$KEYSTORE" -storepass android -keypass android \
      -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
      -dname "CN=Android Debug, O=Android, C=US" >/dev/null 2>&1
  fi
  "$TOOLS/apksigner" sign --ks "$KEYSTORE" --ks-pass pass:android \
    --key-pass pass:android --out "$OUT" "$ROOT/build/aligned.apk"
else
  : "${RELEASE_KEYSTORE:?Set RELEASE_KEYSTORE to your private release keystore path}"
  : "${RELEASE_STORE_PASSWORD:?Set RELEASE_STORE_PASSWORD}"
  : "${RELEASE_KEY_ALIAS:?Set RELEASE_KEY_ALIAS}"
  : "${RELEASE_KEY_PASSWORD:?Set RELEASE_KEY_PASSWORD}"
  if [ ! -f "$RELEASE_KEYSTORE" ]; then
    echo "RELEASE_KEYSTORE does not exist: $RELEASE_KEYSTORE" >&2
    exit 1
  fi
  "$TOOLS/apksigner" sign --ks "$RELEASE_KEYSTORE" --ks-pass env:RELEASE_STORE_PASSWORD \
    --ks-key-alias "$RELEASE_KEY_ALIAS" --key-pass env:RELEASE_KEY_PASSWORD \
    --out "$OUT" "$ROOT/build/aligned.apk"
fi
"$TOOLS/apksigner" verify --verbose "$OUT"
echo "APK: $OUT"
