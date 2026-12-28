# Architecture and privacy

## Architecture boundaries

`MainActivity` is the lifecycle and navigation host. Chat request preparation and generation live in `chat.ChatController`; UI rendering is handled by `ui.chat.ChatScreen` and `MessageAdapter`. Conversation search/actions, provider editing/testing, settings persistence, and memory interactions are owned by their respective screen controllers.

`AppPreferences` intentionally retains the legacy `MainActivity` SharedPreferences file and existing preference keys. `ProviderRepository` uses the existing `AppDb` provider records and `SecretStore` Android Keystore encryption. `MemoryManager` delegates durable extraction to WorkManager and keeps embeddings optional. `MemoryBackupManager` uses a versioned bounded JSON format that excludes embeddings.

## Chat request flow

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
