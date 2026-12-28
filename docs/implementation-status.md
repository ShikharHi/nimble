# Implementation status

This document distinguishes implemented behavior from remaining release work.

## Implemented in the Android app

- OpenAI-compatible provider profiles, model IDs, custom headers, connection testing, streaming and non-streaming chat, cancellation, and Android Keystore-backed API token encryption.
- Tavily web search tool with user-configured API key encrypted using Android Keystore, optional topic and recency filters, and bounded search-result excerpts.
- Approval-gated workspace terminal for the ReAct agent, plus a user-operated terminal screen using an allowlisted set of Android system commands. All commands run inside the private agent workspace with path containment, a 10-second timeout, and bounded output.
- Artifacts & Canvas screen for browsing, editing, saving, deleting, and previewing workspace files. Markdown previews use Markwon; fenced code previews use local Prism4j highlighting.
- Local SQLite conversations and messages, conversation search/list management, pin/archive/delete/rename, message edit/regenerate, and Markdown conversation export.
- Chat UI with a pinned composer, aligned user messages, assistant Markdown, tables, and Prism4j syntax highlighting.
- Personal AI name, preferred form of address, personality instructions, concise/detailed response preference, and dark/light theme.
- Working memory from recent messages, long-term user facts, and episodic conversation summaries.
- Cross-conversation recall using semantic similarity for summaries/facts and keyword matching for older messages.
- Optional quantized MiniLM ONNX model downloaded only after the user enables or accepts semantic retrieval. Inference runs locally; no embedding API is used.
- Memory screen for search, categories, add/edit/delete, pinning, source-chat navigation, automatic extraction controls, JSON memory import/export, clear-all, and model removal.
- WorkManager extraction with retry, stale-result checks, and background status.
- Approximate token budgeting for system instructions, memories, episodic context, summaries, recent messages, and output reserve.
- Core, provider, SQLite/Robolectric, context-budget, and ONNX direct-buffer tests in CI.

## Partially implemented / limitations

- Token budgeting is a conservative estimate, not an exact tokenizer for every provider model.
- Semantic vectors are used for saved facts and conversation summaries. Individual old messages are currently recalled by keyword matching.
- Duplicate suppression is conservative; automatic conflict reconciliation between two contradictory facts is not yet implemented.
- The local embedding model is optional and is not bundled in the APK. First-time installation requires a network download and user consent.

## Remaining before a production release

- Full conversation backup/restore and conversation import (memory JSON import/export is implemented).
- Text/PDF attachments and local document chunking.
- Optional biometric app lock.
- Encrypted SQLite database and a documented recovery/backup strategy.
- Real-device testing on Android 10+ ARM phones, including a first model download, on-device inference, provider streaming, and WorkManager retry after process death.
- A signed release APK. CI builds and publishes ARM-specific installable debug APKs for testing. A production release must be signed with a keystore controlled by the app owner; the repository does not contain one.
