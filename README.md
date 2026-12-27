# Personal AI for Android

An offline-first Android chat app for user-configured OpenAI-compatible chat-completions APIs. This project is implemented in Java with the Android framework because a Flutter SDK was not available in the build environment.

## Build and install

Requirements: JDK 8, Android SDK Platform 24 or newer, Android build tools (`aapt`, `zipalign`, `apksigner`), `curl`, and Maven Central access for the pinned legacy dex/lambda tools. Set `JAVA_HOME` to JDK 8 and `ANDROID_SDK_ROOT` if the SDK is not at `/usr/lib/android-sdk`.

```sh
./tests/run.sh
./build.sh
adb install -r build/outputs/apk/debug/app-debug.apk
```

The default build is a **debug** APK signed with a local debug key. It is not suitable for app-store publishing. To build a release APK, provide a private keystore and its credentials through environment variables:

```sh
BUILD_TYPE=release \
RELEASE_KEYSTORE=/secure/path/release.jks \
RELEASE_STORE_PASSWORD='…' \
RELEASE_KEY_ALIAS='…' \
RELEASE_KEY_PASSWORD='…' \
./build.sh
```

The release build fails if any signing setting is missing or the keystore cannot be found. Keep the keystore and passwords out of the repository and source control. The release output is `build/outputs/apk/release/app-release.apk`. The shell build backports Java 8 lambdas for the bundled legacy dx path, then uses Android SDK APK packaging tools.

## Configure a model

Open **Settings → Add provider** and enter the provider's API base URL (normally ending in `/v1`), model ID, and API token. The app posts to `{base_url}/chat/completions`, sends `Authorization: Bearer …`, and accepts standard OpenAI-compatible JSON and SSE delta events. It supports custom `Name: value` headers, temperature, output-token limit, context-window size, timeout, streaming, and a custom system prompt. Test a connection before switching to that provider. Multiple named provider profiles are stored locally and can be selected from Settings.

The API token is encrypted using AES-GCM with a key held by Android Keystore. Network requests are made only to the configured provider. Messages sent to that provider are visible to it and handled under its own data policies. This app does not provide end-to-end encryption.

## Features

- Locally persisted conversations and messages in SQLite; create, select, rename, pin, archive, delete, search, and Markdown-share conversations.
- OpenAI-compatible streaming/non-streaming completions, cancellation, provider profiles, custom headers, connection test, and readable HTTP/network errors.
- Android Keystore-encrypted provider tokens.
- Persistent personal memories with manual editing, pinning, categories, source-conversation references, and automatic extraction of durable facts and episodic summaries.\n- Hybrid keyword + optional on-device semantic retrieval using a quantized MiniLM model downloaded on demand (about 23 MB); embeddings are generated and stored locally.
- Recent-message context selection bounded by a configurable context size, plus summary and retrieved-memory injection.
- Copy, edit/resend, and regenerate message actions.
- No telemetry, analytics, or mandatory backend.

## Architecture

- `MainActivity`: Android UI, chat interaction, settings, and background task orchestration.
- `OpenAiClient`: HTTP chat-completions client, SSE handling, cancellation, and status/error parsing.
- `ChatRequestBuilder`, `ContextBuilder`, `SseParser`: request and context assembly plus stream parsing.
- `AppDb`: SQLite repositories/schema for conversation metadata, messages, memories, and provider profiles.
- `SecretStore`: per-provider token encryption through Android Keystore AES/GCM.
- `MemoryDeduplicator`: conservative duplicate suppression for extracted facts.\n- `LocalEmbeddingEngine`: on-demand MiniLM model download, checksum verification, WordPiece tokenization, and local ONNX inference for semantic retrieval.

See [docs/architecture.md](docs/architecture.md) and [docs/database.md](docs/database.md).

## Limitations

This is a compact native Android deliverable, not a Flutter project. Markdown is displayed as selectable plain text (without syntax highlighting or rich table rendering). Semantic retrieval is optional: without the downloaded local model, memory recall uses local keyword matching. The local embedding model runs on-device and does not send memory text to an embedding API. Extraction is best-effort after assistant replies, not a durable offline retry queue. Conversation import/backup, file/PDF attachments, biometric app lock, editable history branching, and encrypted SQLite are not implemented. The API provider's service must support the selected model and OpenAI-compatible chat-completions behavior. Network error retries are manual; rate limits are surfaced for the user to retry.
