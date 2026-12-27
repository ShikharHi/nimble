# Local database schema

The app uses SQLite database `personal_ai.db`, schema version 1.

| Table | Purpose | Important columns |
| --- | --- | --- |
| `conversations` | Chat metadata and episodic summary | `id` primary key, `title`, `summary`, `pinned`, `archived`, `updated_at` |
| `messages` | Ordered conversation turns | `id` primary key, `conversation_id`, `role`, `content`, `created_at`; indexed by conversation and ID |
| `memories` | Durable user facts | `id` primary key, `category`, `content`, `source_id`, `pinned`, `updated_at` |
| `providers` | OpenAI-compatible provider profiles without credentials | `id` primary key, `config_json` |

Provider credentials are stored separately in encrypted Android SharedPreferences; the AES key is held by Android Keystore. Deleting a provider profile removes its encrypted token. Deleting a conversation removes its messages; memory records may retain a source conversation ID as historical metadata.

Schema changes must increment `SQLiteOpenHelper`'s database version and implement a non-destructive migration in `AppDb.onUpgrade`.
