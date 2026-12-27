#!/bin/sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
DEPS="$ROOT/build/test-deps"
CLASSES="$ROOT/build/test-classes"
mkdir -p "$DEPS" "$CLASSES"
JSON="$DEPS/json-20240303.jar"
if [ ! -f "$JSON" ]; then
  curl -fsSL https://repo.maven.apache.org/maven2/org/json/json/20240303/json-20240303.jar -o "$JSON"
fi
javac --release 8 -encoding UTF-8 -cp "$JSON" -d "$CLASSES" \
  "$ROOT/app/src/main/java/com/personalai/app/ApiConfig.java" \
  "$ROOT/app/src/main/java/com/personalai/app/ChatMessage.java" \
  "$ROOT/app/src/main/java/com/personalai/app/ContextBuilder.java" \
  "$ROOT/app/src/main/java/com/personalai/app/TokenEstimator.java" \
  "$ROOT/app/src/main/java/com/personalai/app/ChatRequestBuilder.java" \
  "$ROOT/app/src/main/java/com/personalai/app/SseParser.java" \
  "$ROOT/app/src/main/java/com/personalai/app/MemoryDeduplicator.java" \
  "$ROOT/app/src/main/java/com/personalai/app/ProviderUrlPolicy.java" \
  "$ROOT/tests/CoreTests.java"
"$(command -v java)" -cp "$CLASSES:$JSON" com.personalai.app.CoreTests
mkdir -p "$CLASSES"
javac --release 8 -encoding UTF-8 -cp "$JSON" -d "$CLASSES" \
  "$ROOT/tests/stubs/android/os/Looper.java" \
  "$ROOT/tests/stubs/android/os/Handler.java" \
  "$ROOT/app/src/main/java/com/personalai/app/ApiConfig.java" \
  "$ROOT/app/src/main/java/com/personalai/app/ChatRequestBuilder.java" \
  "$ROOT/app/src/main/java/com/personalai/app/SseParser.java" \
  "$ROOT/app/src/main/java/com/personalai/app/ProviderUrlPolicy.java" \
  "$ROOT/app/src/main/java/com/personalai/app/OpenAiClient.java" \
  "$ROOT/tests/MockProviderTests.java"
"$(command -v java)" -cp "$CLASSES:$JSON" com.personalai.app.MockProviderTests
