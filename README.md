# Personal AI for Android

An offline-first Android chat app for user-configured OpenAI-compatible chat-completions APIs. This project is implemented in Java with the Android framework because a Flutter SDK was not available in the build environment.

## Build and install

Requirements: JDK 17 or newer, Android SDK Platform 24 or newer, Gradle 8.9 or newer, and Maven Central access. Set `ANDROID_SDK_ROOT` if the SDK is not configured automatically.

```sh
./tests/run.sh
./build.sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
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

The release build fails if any signing setting is missing or the keystore cannot be found. Keep the keystore and passwords out of the repository and source control. The release output is `app/build/outputs/apk/release/app-release.apk`. The shell script delegates to the same Gradle Android build used by CI, including ONNX Runtime and its native Android libraries.

## Configure a model

Open **Settings → Add provider** and enter the provider's API base URL (normally ending in `/v1`), model ID, and API token. The app posts to `{base_url}/chat/completions`, sends `Authorization: Bearer …`, and accepts standard OpenAI-compatible JSON and SSE delta events. It supports custom `Name: value` headers, temperature, output-token limit, context-window size, timeout, streaming, and a custom system prompt. Test a connection before switching to that provider. Multiple named provider profiles are stored locally and can be selected from Settings.

The API token is encrypted using AES-GCM with a key held by Android Keystore. Network requests are made only to the configured provider. Messages sent to that provider are visible to it and handled under its own data policies. This app does not provide end-to-end encryption.

## Features

- Locally persisted conversations and messages in SQLite; create, select, rename, pin, archive, delete, search, and Markdown-share conversations.
- OpenAI-compatible streaming/non-streaming completions, cancellation, provider profiles, custom headers, connection test, and readable HTTP/network errors.
- Android Keystore-encrypted provider tokens.
- Persistent personal memories with manual editing, pinning, categories, source-conversation references, and automatic extraction of durable facts and episodic summaries.\n- Hybrid keyword + optional on-device semantic retrieval using a quantized MiniLM model downloaded on demand (about 23 MB); embeddings are generated and stored locally.
- Recent-message context selection bounded by a configurable context size, plus summary and retrieved-memory injection.
- Dedicated searchable memory screen with category filters, manual editing, pinning, source conversation references, and controls for automatic extraction and local semantic retrieval.
- Copy, edit/resend, and regenerate message actions.
- No telemetry, analytics, or mandatory backend.

## Architecture

- `MainActivity`: Android UI, chat interaction, settings, and background task orchestration.
- `OpenAiClient`: HTTP chat-completions client, SSE handling, cancellation, and status/error parsing.
- `ChatRequestBuilder`, `ContextBuilder`, `SseParser`: request and context assembly plus stream parsing.
- `AppDb`: SQLite repositories/schema for conversation metadata, messages, memories, and provider profiles.
- `SecretStore`: per-provider token encryption through Android Keystore AES/GCM.
- `MemoryDeduplicator`: conservative duplicate suppression for extracted facts.
- `MemoryExtractionWorker`: durable, retryable extraction of long-term facts and episodic summaries.
- `LocalEmbeddingEngine`: on-demand MiniLM model download, checksum verification, WordPiece tokenization, and local ONNX inference for semantic retrieval.
- `TokenEstimator`: approximate token budgeting for system prompt, memories, summaries, and recent messages.
- Markwon: native Markdown, tables, and Prism4j code highlighting.\n- `LocalEmbeddingEngine`: on-demand MiniLM model download, checksum verification, WordPiece tokenization, and local ONNX inference for semantic retrieval.

See [docs/architecture.md](docs/architecture.md) and [docs/database.md](docs/database.md).

## Limitations

This is a native Java Android application. Assistant responses render Markdown, tables, and common code languages with local syntax highlighting. Semantic retrieval is optional: without the downloaded local model, memory recall uses local keyword matching. The local embedding model runs on-device and does not send memory text to an embedding API. Memory extraction is queued through WorkManager with exponential retry after provider/network failures. A newer conversation turn prevents an older extraction from overwriting its summary. Conversation import/backup, file/PDF attachments, biometric app lock, editable history branching, and encrypted SQLite are not implemented. The API provider's service must support the selected model and OpenAI-compatible chat-completions behavior. Chat request retries remain user-controlled; rate limits are surfaced for the user to retry.
