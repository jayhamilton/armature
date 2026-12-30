package com.addf.backend.armature.help.internal;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import ai.djl.huggingface.tokenizers.Encoding;
import ai.djl.huggingface.tokenizers.HuggingFaceTokenizer;
import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The default embedding model: {@code all-MiniLM-L6-v2}, a small sentence model (384 numbers per text), run inside the
 * backend with ONNX Runtime (SPEC-INC-18, 18b). No model server and no key, so it works wherever the backend runs.
 *
 * <p>Two files make the model: the network ({@code model.onnx}, about 90 MB) and its tokenizer ({@code tokenizer.json},
 * which splits text into the word pieces the model knows). Each is read from its {@code armature.help.embedding.*}
 * setting: an {@code https} address is downloaded once into the cache folder, a {@code file:} path is read where it is,
 * for networks that block the download. Either way its SHA-256 must match its setting, so a changed or broken file is
 * never run.
 *
 * <p>Embedding a text: the tokenizer gives its word pieces (at most 256); the model gives 384 numbers for each piece;
 * their mean is the text's embedding. That is how the model was trained to be used ("mean pooling").
 */
@SecondaryAdapter
class OnnxEmbeddingSource implements EmbeddingSource {

    static final int MAX_PIECES = 256;
    private static final Logger log = LoggerFactory.getLogger(OnnxEmbeddingSource.class);

    private final String model;
    private final String modelSha256;
    private final String tokenizer;
    private final String tokenizerSha256;
    private final Path cache;

    OnnxEmbeddingSource(String model, String modelSha256, String tokenizer, String tokenizerSha256, Path cache) {
        this.model = model;
        this.modelSha256 = modelSha256.toLowerCase();
        this.tokenizer = tokenizer;
        this.tokenizerSha256 = tokenizerSha256.toLowerCase();
        this.cache = cache;
    }

    @Override
    public String name() {
        return "all-MiniLM-L6-v2-" + modelSha256.substring(0, 12);
    }

    @Override
    public Embedder open() throws Exception {
        Path tokenizerFile = local(tokenizer, tokenizerSha256, "tokenizer", ".json");
        Path modelFile = local(model, modelSha256, "all-MiniLM-L6-v2", ".onnx");
        HuggingFaceTokenizer pieces = HuggingFaceTokenizer.newInstance(tokenizerFile, Map.of("truncation", "true",
                "maxLength", String.valueOf(MAX_PIECES), "padding", "false", "addSpecialTokens", "true"));
        OrtEnvironment environment = OrtEnvironment.getEnvironment();
        OrtSession session = environment.createSession(modelFile.toString(), new OrtSession.SessionOptions());
        return texts -> {
            List<float[]> vectors = new ArrayList<>(texts.size());
            for (String text : texts) {
                vectors.add(embed(environment, session, pieces, text));
            }
            return vectors;
        };
    }

    private static float[] embed(OrtEnvironment environment, OrtSession session, HuggingFaceTokenizer pieces,
            String text) {
        Encoding encoding;
        synchronized (pieces) {
            encoding = pieces.encode(text);
        }
        long[] mask = encoding.getAttentionMask();
        Map<String, long[]> wanted = Map.of("input_ids", encoding.getIds(), "attention_mask", mask, "token_type_ids",
                encoding.getTypeIds());
        Map<String, OnnxTensor> inputs = new java.util.HashMap<>();
        try {
            for (String name : session.getInputNames()) {
                inputs.put(name, OnnxTensor.createTensor(environment, new long[][] { wanted.get(name) }));
            }
            try (OrtSession.Result result = session.run(inputs)) {
                float[][] perPiece = ((float[][][]) result.get(0).getValue())[0];
                float[] mean = new float[perPiece[0].length];
                double counted = 0;
                for (int piece = 0; piece < perPiece.length; piece++) {
                    if (mask[piece] == 0) {
                        continue;
                    }
                    counted++;
                    for (int i = 0; i < mean.length; i++) {
                        mean[i] += perPiece[piece][i];
                    }
                }
                for (int i = 0; i < mean.length; i++) {
                    mean[i] = (float) (mean[i] / Math.max(counted, 1));
                }
                return mean;
            }
        } catch (OrtException failed) {
            throw new IllegalStateException("The embedding model could not run: " + failed.getMessage(), failed);
        } finally {
            inputs.values().forEach(OnnxTensor::close);
        }
    }

    /** One of the model's files on this machine, downloaded if need be, its checksum checked. */
    Path local(String location, String sha256, String name, String extension) throws IOException {
        if (location.startsWith("file:")) {
            Path file = Path.of(URI.create(location));
            check(file, sha256, location, false);
            return file;
        }
        Path file = cache.resolve(name + "-" + sha256 + extension);
        if (Files.exists(file)) {
            check(file, sha256, location, true);
            return file;
        }
        Files.createDirectories(cache);
        Path partial = Files.createTempFile(cache, name, ".part");
        log.info("Downloading the help search's {} from {} into {}", name, location, cache);
        try (InputStream in = URI.create(location).toURL().openStream()) {
            Files.copy(in, partial, StandardCopyOption.REPLACE_EXISTING);
        }
        check(partial, sha256, location, true);
        Files.move(partial, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        return file;
    }

    private static void check(Path file, String sha256, String location, boolean ours) throws IOException {
        String actual = sha256(file);
        if (!actual.equals(sha256)) {
            if (ours) {
                Files.deleteIfExists(file);
            }
            throw new IOException("The file at " + location + " has SHA-256 " + actual + ", not " + sha256);
        }
    }

    static String sha256(Path file) throws IOException {
        try (DigestInputStream in = new DigestInputStream(Files.newInputStream(file),
                MessageDigest.getInstance("SHA-256"))) {
            in.transferTo(OutputStream.nullOutputStream());
            return HexFormat.of().formatHex(in.getMessageDigest().digest());
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
