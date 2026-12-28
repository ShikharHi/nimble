package com.personalai.app;

import android.content.Context;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtSession;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.LongBuffer;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Optional local sentence embeddings for semantic memory.
 * Model weights are downloaded on demand, stored only in app-private storage,
 * verified with SHA-256, and never sent to a remote inference service.
 */
public final class LocalEmbeddingEngine implements AutoCloseable {
    public interface DownloadListener {
        void onProgress(int percent);
    }

    static final String MODEL_NAME = "all-MiniLM-L6-v2 (quantized)";
    static final long MODEL_BYTES = 23L * 1024L * 1024L;
    private static final String MODEL_URL =
            "https://huggingface.co/Arhenniuss/all-MiniLM-L6-v2/resolve/main/onnx/model_quantized.onnx";
    private static final String VOCAB_URL =
            "https://huggingface.co/Arhenniuss/all-MiniLM-L6-v2/resolve/main/vocab.txt";
    private static final String MODEL_SHA256 =
            "afdb6f1a0e45b715d0bb9b11772f032c399babd23bfc31fed1c170afc848bdb1";
    private static final int MAX_TOKENS = 256;
    private static final Pattern BASIC_TOKEN = Pattern.compile("[\\p{L}\\p{N}]+|[^\\s\\p{L}\\p{N}]");

    private final Context context;
    private final File modelFile;
    private final File vocabFile;
    private OrtEnvironment environment;
    private OrtSession session;
    private WordPieceTokenizer tokenizer;

    public LocalEmbeddingEngine(Context context) {
        this.context = context.getApplicationContext();
        File directory = new File(this.context.getNoBackupFilesDir(), "embedding-models");
        if (!directory.exists()) directory.mkdirs();
        modelFile = new File(directory, "minilm-l6-v2-int8.onnx");
        vocabFile = new File(directory, "minilm-vocab.txt");
    }

    public synchronized boolean isInstalled() {
        return modelFile.isFile() && modelFile.length() > 1024 * 1024L
                && vocabFile.isFile() && vocabFile.length() > 10000L;
    }

    public synchronized long installedBytes() {
        return (modelFile.isFile() ? modelFile.length() : 0)
                + (vocabFile.isFile() ? vocabFile.length() : 0);
    }

    public synchronized void download(DownloadListener listener) throws Exception {
        File modelPart = new File(modelFile.getParentFile(), modelFile.getName() + ".part");
        File vocabPart = new File(vocabFile.getParentFile(), vocabFile.getName() + ".part");
        downloadFile(MODEL_URL, modelPart, listener, 0, 95);
        String hash = sha256(modelPart);
        if (!MODEL_SHA256.equalsIgnoreCase(hash)) {
            modelPart.delete();
            throw new IllegalStateException("The embedding model failed its integrity check.");
        }
        downloadFile(VOCAB_URL, vocabPart, listener, 95, 5);
        if (vocabPart.length() < 10000L) {
            vocabPart.delete();
            throw new IllegalStateException("The embedding tokenizer file is incomplete.");
        }
        if (modelFile.exists()) modelFile.delete();
        if (vocabFile.exists()) vocabFile.delete();
        if (!modelPart.renameTo(modelFile) || !vocabPart.renameTo(vocabFile)) {
            modelFile.delete();
            vocabFile.delete();
            throw new IllegalStateException("Could not install the embedding model.");
        }
        synchronized (this) {
            closeSession();
            tokenizer = null;
        }
        if (listener != null) listener.onProgress(100);
    }

    public synchronized void uninstall() {
        closeSession();
        tokenizer = null;
        modelFile.delete();
        vocabFile.delete();
        new File(modelFile.getParentFile(), modelFile.getName() + ".part").delete();
        new File(vocabFile.getParentFile(), vocabFile.getName() + ".part").delete();
    }

    private void downloadFile(String address, File destination, DownloadListener listener,
                              int startPercent, int percentSpan) throws Exception {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(address);
            if (!"https".equalsIgnoreCase(url.getProtocol())) {
                throw new IllegalArgumentException("Model downloads must use HTTPS.");
            }
            connection = (HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(20000);
            connection.setReadTimeout(60000);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("User-Agent", "PersonalAI-Android/1.0");
            int status = connection.getResponseCode();
            if (status < 200 || status >= 300) throw new IllegalStateException("Model download failed (HTTP " + status + ").");
            long total = connection.getContentLengthLong();
            try (InputStream input = connection.getInputStream();
                 FileOutputStream output = new FileOutputStream(destination)) {
                byte[] buffer = new byte[32 * 1024];
                long received = 0;
                int read;
                while ((read = input.read(buffer)) != -1) {
                    received += read;
                    if (received > 100L * 1024L * 1024L) throw new IllegalStateException("Downloaded model file is unexpectedly large.");
                    output.write(buffer, 0, read);
                    if (listener != null && total > 0) {
                        int fraction = (int) Math.min(100, (received * 100L) / total);
                        listener.onProgress(startPercent + (fraction * percentSpan / 100));
                    }
                }
                output.getFD().sync();
            }
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    public synchronized float[] embed(String text) throws Exception {
        if (!isInstalled()) throw new IllegalStateException("The local embedding model is not installed.");
        ensureSession();
        long[] ids = tokenizer.encode(text, MAX_TOKENS);
        long[] mask = new long[MAX_TOKENS];
        long[] segments = new long[MAX_TOKENS];
        for (int i = 0; i < ids.length; i++) mask[i] = ids[i] == tokenizer.padId ? 0 : 1;

        Map<String, OnnxTensor> inputs = new HashMap<>();
        try {
            Map<String, ai.onnxruntime.NodeInfo> inputInfo = session.getInputInfo();
            if (!inputInfo.containsKey("input_ids")) throw new IllegalStateException("Embedding model is missing input_ids.");
            LongBuffer idBuffer = directLongBuffer(ids);
            LongBuffer maskBuffer = directLongBuffer(mask);
            LongBuffer segmentBuffer = directLongBuffer(segments);
            inputs.put("input_ids", OnnxTensor.createTensor(environment, idBuffer, new long[]{1, MAX_TOKENS}));
            if (inputInfo.containsKey("attention_mask")) {
                inputs.put("attention_mask", OnnxTensor.createTensor(environment, maskBuffer, new long[]{1, MAX_TOKENS}));
            }
            if (inputInfo.containsKey("token_type_ids")) {
                inputs.put("token_type_ids", OnnxTensor.createTensor(environment, segmentBuffer, new long[]{1, MAX_TOKENS}));
            }
            try (OrtSession.Result result = session.run(inputs)) {
                if (result.size() == 0) throw new IllegalStateException("Embedding model returned no output.");
                Object output = result.get(0).getValue();
                float[] vector = extractVector(output, mask);
                normalize(vector);
                return vector;
            }
        } finally {
            for (OnnxTensor tensor : inputs.values()) tensor.close();
        }
    }

    static LongBuffer directLongBuffer(long[] values) {
        ByteBuffer bytes = ByteBuffer.allocateDirect(values.length * Long.BYTES)
                .order(ByteOrder.nativeOrder());
        LongBuffer buffer = bytes.asLongBuffer();
        buffer.put(values);
        buffer.rewind();
        return buffer;
    }

    private void ensureSession() throws Exception {
        if (session != null && tokenizer != null) return;
        if (environment == null) environment = OrtEnvironment.getEnvironment();
        OrtSession.SessionOptions options = new OrtSession.SessionOptions();
        options.setIntraOpNumThreads(2);
        options.setInterOpNumThreads(1);
        session = environment.createSession(modelFile.getAbsolutePath(), options);
        options.close();
        tokenizer = new WordPieceTokenizer(vocabFile);
    }

    private static float[] extractVector(Object value, long[] mask) {
        if (value instanceof float[][]) {
            float[][] rows = (float[][]) value;
            if (rows.length == 0) throw new IllegalStateException("Empty embedding output.");
            return rows[0].clone();
        }
        if (value instanceof float[][][]) {
            float[][][] batch = (float[][][]) value;
            if (batch.length == 0 || batch[0].length == 0) throw new IllegalStateException("Empty token embeddings.");
            int dimensions = batch[0][0].length;
            float[] pooled = new float[dimensions];
            long count = 0;
            for (int i = 0; i < Math.min(batch[0].length, mask.length); i++) {
                if (mask[i] == 0) continue;
                for (int d = 0; d < dimensions; d++) pooled[d] += batch[0][i][d];
                count++;
            }
            if (count == 0) throw new IllegalStateException("No tokens were embedded.");
            for (int d = 0; d < dimensions; d++) pooled[d] /= count;
            return pooled;
        }
        throw new IllegalStateException("Unsupported embedding model output: " +
                (value == null ? "null" : value.getClass().getSimpleName()));
    }

    private static void normalize(float[] vector) {
        double norm = 0;
        for (float value : vector) norm += value * value;
        norm = Math.sqrt(norm);
        if (norm == 0) throw new IllegalStateException("Embedding model returned a zero vector.");
        for (int i = 0; i < vector.length; i++) vector[i] /= (float) norm;
    }

    private static String sha256(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream input = new FileInputStream(file)) {
            byte[] buffer = new byte[32 * 1024];
            int read;
            while ((read = input.read(buffer)) != -1) digest.update(buffer, 0, read);
        }
        StringBuilder value = new StringBuilder();
        for (byte b : digest.digest()) value.append(String.format(Locale.ROOT, "%02x", b & 0xff));
        return value.toString();
    }

    private synchronized void closeSession() {
        try { if (session != null) session.close(); } catch (Exception ignored) {}
        session = null;
    }

    @Override public synchronized void close() {
        closeSession();
        // OrtEnvironment.getEnvironment() is process-wide; do not close the shared singleton here.
        environment = null;
        tokenizer = null;
    }

    private static final class WordPieceTokenizer {
        private final Map<String, Integer> vocabulary = new HashMap<>();
        final int padId;
        private final int unknownId;
        private final int clsId;
        private final int sepId;

        WordPieceTokenizer(File file) throws Exception {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    new FileInputStream(file), StandardCharsets.UTF_8))) {
                String line;
                int index = 0;
                while ((line = reader.readLine()) != null) vocabulary.put(line.trim(), index++);
            }
            padId = required("[PAD]");
            unknownId = required("[UNK]");
            clsId = required("[CLS]");
            sepId = required("[SEP]");
        }

        long[] encode(String input, int length) {
            ArrayList<Integer> tokens = new ArrayList<>();
            tokens.add(clsId);
            String normalized = Normalizer.normalize(input == null ? "" : input.toLowerCase(Locale.ROOT),
                    Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
            Matcher matcher = BASIC_TOKEN.matcher(normalized);
            while (matcher.find() && tokens.size() < length - 1) {
                String token = matcher.group();
                if (token.trim().isEmpty()) continue;
                if (token.length() > 100) { tokens.add(unknownId); continue; }
                int start = 0;
                ArrayList<Integer> pieces = new ArrayList<>();
                boolean failed = false;
                while (start < token.length()) {
                    int end = token.length();
                    Integer found = null;
                    while (start < end) {
                        String part = token.substring(start, end);
                        if (start > 0) part = "##" + part;
                        found = vocabulary.get(part);
                        if (found != null) break;
                        end--;
                    }
                    if (found == null) { failed = true; break; }
                    pieces.add(found);
                    start = end;
                }
                if (failed) tokens.add(unknownId);
                else for (Integer piece : pieces) {
                    if (tokens.size() >= length - 1) break;
                    tokens.add(piece);
                }
            }
            tokens.add(sepId);
            long[] result = new long[length];
            for (int i = 0; i < length; i++) result[i] = i < tokens.size() ? tokens.get(i) : padId;
            return result;
        }

        private int required(String token) {
            Integer id = vocabulary.get(token);
            if (id == null) throw new IllegalStateException("Embedding vocabulary is missing " + token + ".");
            return id;
        }
    }
}
