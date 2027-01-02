# Nimble

**Nimble is a personal AI agent for Android.** It combines an OpenAI-compatible chat interface with a Kotlin ReAct agent, local conversation and memory storage, Android device actions, web search, a restricted workspace terminal, and in-chat file attachments with a Canvas editor.

The app is built with **Kotlin, Jetpack Compose, and Material 3**. It runs on-device for its UI, local storage, memory retrieval, file workspace, and tool execution. A model provider is configured by the user for AI inference; Tavily is optional and used only when the user configures a Tavily key.

- **Current preview:** v0.2.0-preview.3
- **Application ID:** com.personalai.app
- **Minimum Android version:** Android 7.0 (API 24)
- **Compile / target SDK:** 35
- **Supported native ABIs:** ARM64 (arm64-v8a) and ARMv7 (armeabi-v7a)

## What Nimble can do

### AI chat and ReAct agent

- Chat with a user-configured OpenAI-compatible Chat Completions provider.
- The chat runs through Nimble's Kotlin ReAct runtime: the model can request tools, Nimble executes the tools, returns their results to the model, and continues for up to eight model/tool steps.
- Tool calls and task events are persisted locally. The UI shows thinking, tool execution, approval, completion, and failure states.
- User-configured provider profiles include a base URL, model ID, API token, optional custom headers, temperature, output-token limit, timeout, and system instructions.
- Supports remote HTTPS endpoints and local loopback endpoints. The provider must implement OpenAI-compatible Chat Completions and tool calling.
- This is a custom Kotlin agent loop; it does not use LangGraph.

### Built-in agent tools

| Tool | What it does | Approval |
| --- | --- | --- |
| workspace_list | List files in the current agent workspace | No |
| workspace_read | Read a UTF-8 workspace file | No |
| workspace_write | Create or replace a workspace file | Yes |
| workspace_mkdir | Create a workspace directory | Yes |
| present_ui | Present a validated native interactive UI inside the current assistant reply | No |
| memory_search | Search saved memories for the current agent | No |
| memory_save | Save a durable fact to local agent memory | Yes |
| device_time | Read the device's current date, time, and time zone | No |
| web_search | Search the live web with Tavily | No |
| terminal_exec | Run one restricted command in the agent workspace | Yes, every command |
| device_screen | Read a structured snapshot of the visible screen | Requires enabled Accessibility service |
| device_tap | Tap a visible screen element | Yes |
| device_type | Enter text into another app | Yes |
| device_scroll | Scroll the current screen | Yes |
| device_launch_app | Launch an installed Android app | Yes |

Protected tool calls display an approval dialog with the requested tool and arguments. Denied actions are not executed. Device actions require the user to enable Nimble's Accessibility service in Android settings; actions that affect another app require individual approval.

### Tavily web search

- Add a personal Tavily API key in **Settings → Web search**.
- Test the key before saving it; replace or remove the saved key from Settings.
- The key is encrypted at rest with AES-GCM using a key held by Android Keystore.
- The agent's web_search tool supports general, news, and finance topics, plus day, week, month, and year recency filters.
- Search returns a short answer when available, source titles, URLs, and excerpts.
- Web search is unavailable until the user supplies a valid Tavily key. Nimble does not bundle a shared search credential.

### Workspace terminal

Nimble includes a small Android system-command runner based on Android's Toybox. It is not a general Linux shell and does not install a separate Linux distribution.

An optional Termux connection diagnostic is available in Settings. It uses Termux's documented RUN_COMMAND intent to verify the external-command permission and report whether Python, Node.js, and Git are installed. The full Termux agent-terminal backend and synchronization with Nimble Artifacts are not enabled yet; the restricted Toybox runner remains the active terminal.

Supported commands:

- Navigation: help, pwd, cd, ls
- Read and search: cat, head, tail, grep, find, wc
- Basic file operations: mkdir, touch, cp, mv, rm
- Utilities: echo, date, id, uname

Safety boundaries:

- Commands run as the Android app user, from the current agent's private workspace.
- The command parser does not invoke a shell. Pipes, redirection, command substitution, shell scripts, and chained commands are not supported.
- Absolute paths and paths that escape the workspace are rejected.
- Only the supported commands and limited options are accepted; recursive directory deletion is disabled.
- Commands stop after 10 seconds and output is capped.
- Every terminal command requested by the agent requires user approval. Commands typed directly into the Terminal screen are user-initiated.

Python, Node.js, Git, package managers, root access, and arbitrary Linux utilities are not included or guaranteed.

### In-chat files and Canvas

- When the agent creates or updates a deliverable with `workspace_write`, the file path is attached to that assistant reply. The attachment is persisted with the message, so it remains available when the conversation is reopened.
- Tap a file attachment in the chat to open it in Canvas. Canvas provides an edit view and a preview view; save and delete actions operate on the agent's private workspace.
- Use the composer's **+** menu to create a new file, browse all workspace files, or open the terminal. The workspace browser is a secondary destination, not a permanent sidebar item.
- Browse nested workspace files, open, edit, save, delete, and refresh files. Preview Markdown and view source code with local Prism4j syntax highlighting.
- The artifact browser limits traversal depth and file count, and excludes the terminal's temporary directory.
- When useful, the agent can call `present_ui` to add a small interactive view directly inside its assistant reply. Version 1 supports text, stats, bullet lists, dividers, and buttons that send a follow-up prompt or open an existing workspace file. These components are validated and rendered with native Jetpack Compose.

Canvas is a contextual file editor and preview, not a collaborative or infinite whiteboard. Generated UI is a constrained set of native components, not a general web runtime; arbitrary model-authored HTML, JavaScript, and CSS are not executed.

### Conversations

- Create and switch between conversations.
- Search messages across conversations.
- Rename, pin, archive, unarchive, and delete conversations.
- Edit a user message and remove the following assistant response, regenerate an assistant response, copy messages, and export a conversation as Markdown.

### Personal memory

- Store durable facts and preferences locally, with categories, pins, and source-conversation references.
- Automatic memory extraction runs through Android WorkManager and can retry after provider/network failures.
- Retrieve relevant context using local keyword matching and optional semantic similarity.
- Optional semantic retrieval uses a quantized all-MiniLM-L6-v2 ONNX model (about 23 MB) downloaded on demand after the user enables it.
- The embedding model runs locally on the device; memory text is not sent to a third-party embedding API.
- Manage memories from the Memory screen, including search, edit, pin, delete, JSON export/import, and clear-all.
- If the embedding model is not installed or semantic retrieval is disabled, keyword-based retrieval remains available.

### Personalization and appearance

- Set the assistant name, preferred form of address, personality instructions, and detailed-response preference.
- Switch between dark and light themes.
- Manage model providers and saved API credentials in Settings.

## Screens

The primary navigation is chat-first:

- **Chat** — the main workspace for conversations, tool activity, generated answers, and file attachments.
- **Search chats** — conversation history and global message search.
- **Recent** — the latest conversations.
- **More** — Memory, model providers, and Settings.
- The composer's **+** menu provides Create a file, Browse workspace, Terminal, Memory, and Model providers. Canvas opens from a file attachment in the conversation.

## Architecture

The application is Kotlin-native. There are no Java source files in the current application implementation.

| Area | Implementation |
| --- | --- |
| Android UI | Jetpack Compose, Material 3, chat-first modal drawer, contextual composer menu, in-chat Canvas dialog |
| App entry point | ComposeMainActivity |
| Chat orchestration | Chat UI delegates requests to AgentBackend and AgentRuntime |
| Agent loop | Custom Kotlin ReAct loop in AgentRuntime; maximum eight model/tool iterations |
| Model adapter | OpenAiCompatibleAgentModel using HTTP Chat Completions and function/tool calling |
| Tool registration | ToolRegistry and AgentTool definitions exposed as OpenAI-compatible function schemas |
| Agent history | AgentStore in a separate local SQLite database for agent tasks and tool events |
| Conversations and memory | AppDb local SQLite database |
| Credentials | SecretStore with AES-GCM and Android Keystore |
| Provider profiles | ProviderRepository and AppPreferences |
| Agent files | WorkspaceManager under the app's private files directory, separated by agent ID |
| Generated answer UI | Versioned JSON validated by present_ui and rendered with native Compose allowlisted components |
| Terminal | AndroidTerminalRunner using Toybox through ProcessBuilder, without a shell |
| Local embeddings | LocalEmbeddingEngine using ONNX Runtime and a downloaded MiniLM model |
| Background memory work | MemoryManager and Android WorkManager |
| Markdown and code | Markwon, tables extension, Prism4j grammar bundle |

### Main source locations

- app/src/main/java/com/personalai/app/ComposeMainActivity.kt — application lifecycle, navigation state, and screen wiring.
- app/src/main/java/com/personalai/app/ui/compose/ — Compose app shell, chat, inline file attachments and Canvas, conversations, providers, memory, settings, workspace browser, and Terminal screens.
- app/src/main/java/com/personalai/app/agent/AgentBackend.kt — agent composition root and built-in tool registration.
- app/src/main/java/com/personalai/app/agent/runtime/AgentRuntime.kt — ReAct loop, context assembly, approval flow, and task events.
- app/src/main/java/com/personalai/app/agent/runtime/OpenAiCompatibleAgentModel.kt — OpenAI-compatible tool-calling model adapter.
- app/src/main/java/com/personalai/app/agent/tools/ — tool contracts, registry, Tavily search, memory, workspace, and device tools.
- app/src/main/java/com/personalai/app/agent/terminal/ — command parser, Android runner, and agent terminal tool.
- app/src/main/java/com/personalai/app/agent/workspace/WorkspaceManager.kt — private workspace and artifact file operations.
- app/src/main/java/com/personalai/app/AppDb.kt — conversations, messages, provider metadata, memories, and local embeddings.
- app/src/main/java/com/personalai/app/SecretStore.kt — encrypted API credentials.
- app/src/main/java/com/personalai/app/LocalEmbeddingEngine.kt — local model download, verification, tokenization, and ONNX inference.
- app/src/main/java/com/personalai/app/memory/MemoryManager.kt — memory extraction scheduling and semantic-index management.
- app/src/main/java/com/personalai/app/MarkdownRendererFactory.kt and NimblePrismBundle.kt — Markdown, tables, and local syntax highlighting.

## Data, privacy, and permissions

- Conversations, memories, provider configuration, agent task history, and workspace files are stored locally in the app's private storage.
- Provider API tokens and the Tavily API key are encrypted at rest with Android Keystore-backed AES-GCM.
- When you chat, prompts, relevant conversation context, and tool schemas are sent to the model provider you configured. The provider processes the request under its own terms and privacy policy.
- When web_search is used, the Tavily key and search query are sent to Tavily to perform the search.
- Screen inspection and device interaction require the user to enable Nimble's Accessibility service. The service can read visible UI content; actions that change another app require explicit approval.
- The app does not require a Nimble-operated backend or account to use its local features.
- The SQLite databases are local app data; they are not currently encrypted as whole databases. API credentials have separate encryption.
- Uninstalling the app or clearing its data removes its private local data unless the user has separately exported a supported backup. Memory JSON export is available; full conversation backup/restore is not implemented.

## Build and test

### Requirements

- JDK 17 or newer.
- Gradle 8.9 or newer installed and available on PATH.
- Android SDK with Platform 35.
- Network access to Google Maven and Maven Central for dependency resolution.
- Set ANDROID_SDK_ROOT if the Android SDK is not detected automatically.

This repository currently uses the system Gradle executable; it does not include a Gradle wrapper.

### Run unit tests

```sh
sh tests/run.sh
```

This runs the Android/Kotlin local unit-test task with Robolectric support.

### Build a debug APK

```sh
./build.sh
```

The script runs Gradle's :app:assembleDebug task. ABI splits are configured for ARM64 and ARMv7, along with a universal debug APK. Outputs are written under app/build/outputs/apk/debug/.

To install an ARM64 APK on a connected device:

```sh
adb install -r app/build/outputs/apk/debug/app-arm64-v8a-debug.apk
```

### Build a signed release APK

Provide a private signing keystore and its credentials through environment variables:

```sh
BUILD_TYPE=release \
RELEASE_KEYSTORE=/secure/path/release.jks \
RELEASE_STORE_PASSWORD='your-store-password' \
RELEASE_KEY_ALIAS='your-key-alias' \
RELEASE_KEY_PASSWORD='your-key-password' \
./build.sh
```

The script refuses to build a release if signing values are missing or the keystore does not exist. Never commit the keystore or passwords. Release outputs are written under app/build/outputs/apk/release/.

### Continuous integration and preview releases

The GitHub Actions Tests workflow runs on pushes to main and selected development branches, and on pull requests targeting main. It:

1. Sets up JDK 17 and Gradle 8.9.
2. Checks the build script syntax.
3. Runs the Kotlin Android unit tests.
4. Compiles the debug APK.
5. Verifies the universal APK contains ARM64 and ARMv7 native libraries only.
6. Uploads debug APKs as a short-lived Actions artifact.

A successful qualifying release commit on main triggers the preview-release workflow, which publishes the ARM64 and ARMv7 debug APKs to GitHub Releases. These are debug builds for testing, not production/Play Store-signed packages.

## Current release

**Nimble v0.2.0 Preview 3** — [Release notes and APK downloads](https://github.com/ShikharHi/nimble/releases/tag/v0.2.0-preview.3).

## Known limitations and not-yet-implemented features

- The active agent terminal is still the restricted Android Toybox runner. Termux connection diagnostics are available, but Termux command execution through the agent and shared workspace/artifact synchronization are not implemented yet.
- No bundled Linux environment, package manager, Python, Node.js, or Git CLI; these require the separate Termux app and user-managed package installation.
- Canvas is a contextual text/Markdown/code editor and preview, not a full IDE or visual whiteboard.
- Generated UI is currently limited to the validated native components exposed by `present_ui`; arbitrary HTML/JavaScript execution and a general-purpose web component runtime are intentionally unsupported.
- The ReAct loop is bounded to eight model/tool steps per run; long tasks may need a follow-up prompt.
- The model adapter uses non-streaming Chat Completions for the ReAct tool loop.
- The app does not currently provide cloud sync, user accounts, or a hosted Nimble backend.
- The local SQLite databases are not encrypted as a whole.
- Full conversation backup/restore and conversation import are not implemented. Memory JSON import/export is supported.
- File/PDF chat attachments and local document RAG are not implemented.
- Biometric app lock is not implemented.
- The local embedding model is optional, downloaded on demand, and requires network access for its initial download.
- Provider compatibility depends on the selected service supporting the OpenAI-compatible Chat Completions and tool-calling format.
- Real-device behavior can vary by Android version and OEM; Accessibility service access must be enabled manually for device tools.

## License

No license file is currently included in this repository. All rights are reserved unless the repository owner adds a license.
