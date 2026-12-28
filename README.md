# Personal AI for Android

An offline-first Android chat app for user-configured OpenAI-compatible chat-completions APIs. This project is implemented in Java with the Android framework because a Flutter SDK was not available in the build environment.

## Build and install

Requirements: JDK 17 or newer, Android SDK Platform 35, Gradle 8.9 or newer, and Maven Central access. The app supports Android 7.0+ (API 24) and targets API 35. Set `ANDROID_SDK_ROOT` if the SDK is not configured automatically.

```sh
./tests/run.sh
./build.sh
adb install -r app/build/outputs/apk/debug/app-arm64-v8a-debug.apk
```

The default build is a **debug** APK signed with a local debug key. It is for device testing, not app-store publishing. Successful CI runs also publish ARM-specific debug APKs as a 7-day GitHub Actions artifact. The build excludes x86 native libraries to avoid shipping unused ONNX Runtime binaries. To build a release APK, provide a private keystore and its credentials through environment variables:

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
- Persistent personal memories with manual editing, pinning, categories, source-conversation references, automatic durable-fact extraction, and episodic summaries.
- Hybrid keyword + optional on-device semantic retrieval using a quantized MiniLM model downloaded on demand (about 23 MB); embeddings are generated and stored locally.
- Dedicated searchable memory screen with category filters, manual editing, pinning, source conversation links, JSON export/import, clear-all controls, and settings for recall, extraction, and semantic retrieval.
- Bounded context assembly using estimated tokens, recent messages, episodic summaries, and retrieved memories.
- Native Markdown, tables, and local Prism4j syntax highlighting for common code languages.
- Durable WorkManager memory extraction with exponential retry after provider/network failures.
- Personal AI name, preferred form of address, personality/response-style settings, and dark/light themes.
- No telemetry, analytics, or mandatory backend.

## Architecture

- `MainActivity`: Android Activity/lifecycle and top-level navigation only; screen and business responsibilities are delegated to controllers.
- `chat.ChatSessionController` / `chat.ChatController`: chat presentation and user actions are separated from request validation, context assembly, memory recall, OpenAI-compatible streaming, cancellation, and assistant-turn persistence.
- `ui.chat.ChatScreen` / `MessageAdapter`: chat hierarchy, composer, message rendering, Markdown actions, empty state, and message-row lookup.
- `data.preferences.AppPreferences`: compatibility wrapper around the existing `MainActivity` SharedPreferences file; existing keys are retained.
- `data.repositories.ProviderRepository`: provider profiles, active selection, and Android Keystore-backed API tokens.
- `ui.providers.ProviderScreenController`: provider list, editor, connection tests, activation, and deletion.
- `ui.conversations.ConversationScreenController`: searchable/pinned/archived conversation list, action dialogs, global message search, and Markdown export.
- `ui.settings.SettingsScreenController` / `core.PersonalizationBuilder`: settings persistence and effective assistant system prompt.
- `ui.memory.MemoryScreenController` / `memory.MemoryManager`: memory screen, durable extraction work, optional on-device model download, semantic indexing, and keyword fallback.
- `memory.MemoryBackupController` / `MemoryBackupManager`: asynchronous document-provider I/O and bounded versioned JSON import/export; embeddings are never exported.
- `core.ThemeManager`: light/dark palettes and system-bar styling.
- `AppDb`: SQLite schema and persistence for conversations, messages, memories, provider profiles, and semantic vectors. Database version remains 3.
- `OpenAiClient`: HTTP chat-completions client, SSE handling, cancellation, and provider error parsing.
- `LocalEmbeddingEngine`: optional MiniLM download, SHA-256 verification, WordPiece tokenization, and local ONNX inference.
- Markwon + Prism4j: native Markdown, tables, and code syntax highlighting.

## Limitations

This is a native Java Android application. Assistant responses render Markdown, tables, and common code languages with local syntax highlighting. Semantic retrieval is optional: without the downloaded local model, memory recall uses local keyword matching. The local embedding model runs on-device and does not send memory text to an embedding API. Memory extraction is queued through WorkManager with exponential retry after provider/network failures. A newer conversation turn prevents an older extraction from overwriting its summary. Conversation import/backup, file/PDF attachments, biometric app lock, editable history branching, and encrypted SQLite are not implemented. The API provider's service must support the selected model and OpenAI-compatible chat-completions behavior. Chat request retries remain user-controlled; rate limits are surfaced for the user to retry.
