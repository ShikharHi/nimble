# Personal AI for Android

An offline-first Android chat app for user-configured OpenAI-compatible chat-completions APIs. This project is implemented in Java with the Android framework because a Flutter SDK was not available in the build environment.

## Build and install

Requirements: JDK 8, Android SDK Platform 23 or newer, Android build tools (`aapt`, `zipalign`, `apksigner`), `curl`, and Maven Central access for the pinned legacy dex/lambda tools. Set `JAVA_HOME` to JDK 8 and `ANDROID_SDK_ROOT` if the SDK is not at `/usr/lib/android-sdk`.

```sh
./tests/run.sh
./build.sh
adb install -r build/app/outputs/flutter-apk/app-release.apk
```

The build targets Android 6.0 / API 23 and supports Android 10+. The APK is signed with a locally generated development key (password `android`); generate a private release key before publishing to an app store. The shell build backports Java 8 lambdas for the bundled legacy dx path, then uses Android SDK APK packaging tools.

## Configure a model

Open **Settings → Add provider** and enter the provider's API base URL (normally ending in `/v1`), model ID, and API token. The app posts to `{base_url}/chat/completions`, sends `Authorization: Bearer …`, and accepts standard OpenAI-compatible JSON and SSE delta events. It supports custom `Name: value` headers, temperature, output-token limit, context-window size, timeout, streaming, and a custom system prompt. Test a connection before switching to that provider. Multiple named provider profiles are stored locally and can be selected from Settings.

The API token is encrypted using AES-GCM with a key held by Android Keystore. Network requests are made only to the configured provider. Messages sent to that provider are visible to it and handled under its own data policies. This app does not provide end-to-end encryption.

## Features

- Locally persisted conversations and messages in SQLite; create, select, rename, pin, archive, delete, search, and Markdown-share conversations.
- OpenAI-compatible streaming/non-streaming completions, cancellation, provider profiles, custom headers, connection test, and readable HTTP/network errors.
- Android Keystore-encrypted provider tokens.
- Editable, searchable, pinnable memory records; keyword relevance retrieval; asynchronous LLM-generated episodic summaries and candidate memories with basic duplicate suppression.
- Recent-message context selection bounded by a configurable context size, plus summary and retrieved-memory injection.
- Copy, edit/resend, and regenerate message actions.
- No telemetry, analytics, or mandatory backend.

## Architecture

- `MainActivity`: Android UI, chat interaction, settings, and background task orchestration.
- `OpenAiClient`: HTTP chat-completions client, SSE handling, cancellation, and status/error parsing.
- `ChatRequestBuilder`, `ContextBuilder`, `SseParser`: request and context assembly plus stream parsing.
- `AppDb`: SQLite repositories/schema for conversation metadata, messages, memories, and provider profiles.
- `SecretStore`: per-provider token encryption through Android Keystore AES/GCM.
- `MemoryDeduplicator`: basic duplicate suppression for extracted facts.

See [docs/architecture.md](docs/architecture.md) and [docs/database.md](docs/database.md).

## Limitations

This is a compact native Android deliverable, not a Flutter project. Markdown is displayed as selectable plain text (without syntax highlighting or rich table rendering). Memory retrieval is local keyword-overlap matching rather than embeddings. Extraction is best-effort after assistant replies, not a durable offline retry queue. Conversation import/backup, file/PDF attachments, biometric app lock, editable history branching, and encrypted SQLite are not implemented. The API provider's service must support the selected model and OpenAI-compatible chat-completions behavior. Network error retries are manual; rate limits are surfaced for the user to retry.
