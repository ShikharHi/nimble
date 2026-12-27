# Architecture and privacy

## Request flow

`MainActivity` loads the active provider profile, retrieves up to 80 recent messages, searches memories for keyword overlap (plus pinned facts), and loads the saved conversation summary. `ContextBuilder` assembles the configured system prompt, relevant memories, summary, and recent messages within a character-based context budget. `OpenAiClient` sends a chat-completions request on a worker executor and dispatches SSE chunks to the UI thread. With streaming disabled, it requests a standard JSON response instead. The user can cancel a streaming generation.

After a completed response, a separate best-effort worker requests a compact summary and durable memory candidates from the configured model. It writes the summary and de-duplicated memory facts to SQLite. Extraction errors do not block chat and are not logged with conversation content.

## Persistence

Conversation content, summaries, and memory records are stored in `personal_ai.db` on-device. Provider configuration (excluding tokens) is stored in SQLite. Tokens are encrypted with AES/GCM; the AES key is generated and retained in Android Keystore. Android backup is disabled so private app data is not silently included in device backup.

## Provider protocol

The endpoint is `{base_url}/chat/completions`; a base URL already ending in `/chat/completions` is accepted as-is. Requests include `model`, `messages`, `temperature`, `max_tokens`, and `stream`. `Authorization: Bearer` is added when a token exists; user-defined headers are applied afterward. Streaming consumes `data:` events and extracts `choices[0].delta.content`, ending on the stream close or `[DONE]`. Error bodies and HTTP status are surfaced to the user.

## Privacy

There is no app telemetry or required backend. Provider requests transmit the selected conversation context, relevant memories, and system instructions to the configured provider. The provider's retention and processing policy applies. Local database encryption and biometric app lock are not provided.
