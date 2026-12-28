# Personal AI for Android

An offline-first Android chat app for user-configured OpenAI-compatible chat-completions APIs. The frontend is Kotlin with Jetpack Compose and Material 3. Existing storage, networking, provider, and memory services remain native Android/Java components and are reused by the Compose UI.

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
- OpenAI-compatible streaming/non-streaming completions, cancellation, copy/regenerate assistant responses, edit and resend user messages, provider profiles, custom headers, connection test, and readable HTTP/network errors.
- Kotlin ReAct agent with workspace, local-memory, Android accessibility, device-time, Tavily web search, and approval-gated workspace-terminal tools. Users add their own Tavily key in Settings; it is encrypted with Android Keystore and only sent to Tavily.
- Artifacts & Canvas screen for browsing, editing, saving, deleting, and previewing UTF-8 workspace files, including Markdown and highlighted source-code previews.
- Restricted Android terminal based on ProcessBuilder and system toybox. Commands run as the app user from the private agent workspace, with command allowlisting, path containment, output limits, and timeouts.
- Android Keystore-encrypted provider tokens.
- Persistent personal memories with manual editing, pinning, categories, source-conversation references, automatic durable-fact extraction, and episodic summaries.
- Hybrid keyword + optional on-device semantic retrieval using a quantized MiniLM model downloaded on demand (about 23 MB); embeddings are generated and stored locally.
- Dedicated searchable memory screen with category filters, manual editing, pinning, JSON export/import, clear-all controls, and settings for recall, extraction, and semantic retrieval.
- Bounded context assembly using estimated tokens, recent messages, episodic summaries, and retrieved memories.
- Native Markdown, tables, and local Prism4j syntax highlighting for common code languages.
- Durable WorkManager memory extraction with exponential retry after provider/network failures.
- Personal AI name, preferred form of address, personality/response-style settings, and dark/light themes.
- No telemetry, analytics, or mandatory backend.

## Architecture

- `ComposeMainActivity.kt`: Kotlin Activity, app lifecycle, navigation state, and wiring between Compose screens and existing services.
- `ui.compose.ComposeAppShell`: Material 3 application shell, responsive navigation drawer, chat layout, composer, and Markdown rendering.
- `ui.compose.ComposeConversationScreens`: conversation browsing, global message search, pin/archive/rename/delete actions.
- `ui.compose.ComposeProviderScreens`: provider list, selection, connection testing, and editor dialogs.
- `ui.compose.ComposeMemoryScreens`: saved-memory list, filters, retrieval controls, and local embedding-model controls.
- `ui.compose.ComposeSettingsScreens`: assistant personalization and appearance settings.
- `ui.compose.ComposeDialogs`: shared provider/memory dialogs and common form components.
- `chat.ChatController`: generation state, context assembly, memory recall, OpenAI-compatible streaming, cancellation, and assistant-turn persistence.
- `data.preferences.AppPreferences`: compatibility wrapper around the existing SharedPreferences keys; existing user settings are retained.
- `data.repositories.ProviderRepository`: provider profiles, active selection, and Android Keystore-backed API tokens.
- `core.PersonalizationBuilder`: combines saved assistant settings with provider-specific system instructions.
- `memory.MemoryManager`: durable-fact extraction, optional on-device model download, semantic indexing, and keyword fallback.
- `memory.MemoryBackupController` / `MemoryBackupManager`: asynchronous document-provider I/O and bounded versioned JSON import/export; embeddings are never exported.
- `AppDb`: SQLite schema and persistence for conversations, messages, memories, provider profiles, and semantic vectors. Database version remains 3.
- `OpenAiClient`: HTTP chat-completions client, SSE handling, cancellation, and provider error parsing.
- `LocalEmbeddingEngine`: optional MiniLM download, SHA-256 verification, WordPiece tokenization, and local ONNX inference.
- `agent.tools.TavilySearchClient` / `TavilySearchTool`: bounded HTTPS web search using the user's encrypted Tavily credential.
- `agent.terminal.AndroidTerminalRunner`: allowlisted, timeout- and output-bounded Android system commands confined to the agent workspace.
- `ui.compose.ComposeWorkspaceScreens`: agent file artifacts, Markdown/code preview, editable Canvas, and terminal UI.
- Markwon + Prism4j render assistant Markdown, tables, and code syntax highlighting inside Compose.

## Limitations

This is a native Android application with a Kotlin Jetpack Compose frontend and Java-based data/network/memory services. Assistant responses render Markdown, tables, and common code languages with local syntax highlighting. Semantic retrieval is optional: without the downloaded local model, memory recall uses local keyword matching. The local embedding model runs on-device and does not send memory text to an embedding API. Memory extraction is queued through WorkManager with exponential retry after provider/network failures. A newer conversation turn prevents an older extraction from overwriting its summary. Conversation import/backup, file/PDF attachments, biometric app lock, editable history branching, and encrypted SQLite are not implemented. The terminal is intentionally not a full Linux distribution: it does not include a package manager or guarantee Python, Node.js, Git, or other third-party CLI programs; only the supported Android system commands are exposed. The API provider's service must support the selected model and OpenAI-compatible chat-completions behavior. Web search remains unavailable until the user configures a valid Tavily API key in Settings. Chat request retries remain user-controlled; rate limits are surfaced for the user to retry.
