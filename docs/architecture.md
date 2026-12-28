# Architecture and privacy

## Chat request flow

`MainActivity` coordinates chat state, lifecycle, and asynchronous work. Screen presentation is separated into `ui.chat.ChatScreen` and `ui.chat.MessageAdapter`, `ui.navigation.NavigationDrawer`, `ui.conversations.ConversationsScreen`, `ui.providers.ProvidersScreen`, `ui.providers.ProviderEditor`, `ui.settings.SettingsScreen`, and `ui.memory.MemoryScreen` / `MemoryListView`. These screens receive data and host callbacks rather than owning persistence. Reusable `ui.components.AppButton`, `AppTextField`, and `LineIconDrawable` provide consistent controls; `core.ThemeManager` owns the light/dark palette and system-bar styling. The provider editor is a full-screen, keyboard-resizable form with persistent Cancel/Save actions; provider profiles and encrypted credentials continue to be persisted by `AppDb` and `SecretStore`. The activity loads the active profile and recent conversation turns. When memory recall is enabled, it retrieves pinned and keyword-relevant facts. If local semantic retrieval is enabled and the MiniLM model is installed, the query is embedded off the UI thread and memory ranking combines lexical overlap with cosine similarity. `ContextBuilder` uses `TokenEstimator` to budget the configured system prompt, retrieved memories, episodic summary, recent turns, and output reserve against the selected model's configured context window.

`OpenAiClient` sends the OpenAI-compatible chat-completions request and dispatches SSE chunks to the UI. The user can cancel generation. Assistant output is rendered with Markwon, including tables and Prism4j code highlighting.

## Persistent memory

The memory system has three practical layers:

- Working context: recent messages in the active conversation, selected within the estimated context budget.
- Long-term personal facts: concise user-stated facts with category, pin state, and source conversation ID.
- Episodic context: a compact summary stored on each conversation.

After a completed assistant response, `MainActivity` enqueues a unique `MemoryExtractionWorker` through WorkManager. The worker reads the transcript and provider profile, requests a JSON summary and candidate facts from the configured LLM, validates the response, suppresses duplicates, and saves results to SQLite. WorkManager applies exponential retry on transient failures. The worker checks that the conversation's latest message has not changed before writing the summary, preventing a slow extraction from overwriting newer context.

The optional semantic engine uses a quantized all-MiniLM-L6-v2 ONNX model. The user explicitly enables this feature; the app then downloads the model and tokenizer, verifies the model SHA-256, and stores them in app-private no-backup storage. WordPiece tokenization and ONNX inference run locally. Memory vectors for both durable facts and episodic conversation summaries are stored as SQLite BLOBs. At query time, the app can retrieve semantically similar summaries and keyword-matching messages from other conversations, so questions about earlier discussions can be grounded in stored history. If the model is not installed or inference fails, keyword retrieval remains available. No memory text is sent to an embedding API.

## Persistence and secrets

Conversation content, summaries, memories, and memory vectors are stored in `personal_ai.db` on-device. Provider configuration (excluding tokens) is stored in SQLite. Tokens are encrypted with AES/GCM; the AES key is generated and retained in Android Keystore. Android backup is disabled.

## Provider protocol

The endpoint is `{base_url}/chat/completions`; a base URL already ending in `/chat/completions` is accepted as-is. Requests include `model`, `messages`, `temperature`, `max_tokens`, and `stream`. `Authorization: Bearer` is added from the encrypted token. Streaming consumes `data:` events and extracts `choices[0].delta.content`, ending on stream close or `[DONE]`. Error bodies and HTTP status are surfaced to the user.

## Privacy and limitations

There is no app telemetry or required cloud backend. Provider requests transmit selected conversation context, retrieved memories, and system instructions to the configured provider; that provider's retention and processing policy applies. The local embedding model stays on the device. The SQLite database itself is not encrypted and there is no biometric app lock yet.
