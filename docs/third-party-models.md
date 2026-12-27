# Third-party model notice

## all-MiniLM-L6-v2 (quantized ONNX)

The optional on-device semantic-memory feature downloads the 23 MB quantized ONNX model and its WordPiece vocabulary only after the user enables semantic retrieval or accepts the in-app download prompt.

- Model: [all-MiniLM-L6-v2 int8 ONNX mirror](https://huggingface.co/Arhenniuss/all-MiniLM-L6-v2)
- Upstream model: [sentence-transformers/all-MiniLM-L6-v2](https://huggingface.co/sentence-transformers/all-MiniLM-L6-v2)
- License: Apache-2.0
- Output: 384-dimensional sentence embeddings, mean pooled using the attention mask and L2-normalized.
- Maximum input: 256 WordPiece tokens.
- Model SHA-256: `afdb6f1a0e45b715d0bb9b11772f032c399babd23bfc31fed1c170afc848bdb1`

The app verifies the model SHA-256 before installation. The model and vocabulary are stored in app-private no-backup storage. Inference runs on the device; memory text is not sent to an embedding API. Users can remove the downloaded model from the Memory screen. Removing it clears stored vectors but preserves saved facts and episodic summaries for keyword retrieval.

## Runtime

ONNX Runtime Android is used to execute the model locally. See the upstream [ONNX Runtime Java documentation](https://onnxruntime.ai/docs/get-started/with-java.html).
