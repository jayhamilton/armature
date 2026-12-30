package com.addf.backend.armature.help.internal;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;

import com.addf.backend.armature.help.HelpCatalog;
import com.addf.backend.armature.help.HelpPage;
import com.addf.backend.armature.help.HelpPassage;
import com.addf.backend.armature.help.HelpRetriever;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Finds help passages by meaning (SPEC-INC-18, 18b). Each passage is turned into an embedding, a list of numbers that
 * places text by what it means; a question is embedded the same way, and the passages pointing most nearly the same
 * way (the highest cosine similarity) rank first. That finds the section on Gradient Fill for "make my chart look
 * smoother", which shares no word with it.
 *
 * <p>Nothing here blocks or fails a question. The model is opened and the passages are embedded in the background, and
 * until that is done, or when there is no model, or it stops answering, this finds nothing and the keyword search
 * answers alone. About 400 passages of 384 numbers is well under a megabyte, so the vectors live in memory and a search is
 * a plain loop. They are kept on disk too, keyed by the model's name and each passage's text, so a restart embeds only
 * what changed. When the catalog's pages change, as when a capability is activated, the changed passages are embedded
 * again in the background.
 */
@SecondaryAdapter
public class SemanticRetriever implements HelpRetriever {

    /** Below this cosine similarity a passage is not about the question. */
    static final double MIN_SIMILARITY = 0.25;
    /** The most of a passage that is embedded: about as much as the model reads. */
    static final int MAX_TEXT = 1_000;
    static final int BATCH = 32;
    /** How long after a failure the model is tried again, so a model that comes back is used again. */
    static final java.time.Duration RETRY = java.time.Duration.ofMinutes(5);

    private static final Logger log = LoggerFactory.getLogger(SemanticRetriever.class);

    /** Where the search by meaning stands, for the health endpoint. */
    public enum State { OFF, LOADING, READY, FAILED }

    private final HelpCatalog catalog;
    private final EmbeddingSource source;
    private final Path cacheDir;
    private final Executor background;
    private final AtomicBoolean working = new AtomicBoolean();

    private volatile State state;
    private volatile String reason = "";
    private volatile Embedder model;
    private volatile Index index;
    private volatile long failedAt;

    /**
     * @param source the embedding model, or null for none
     * @param background runs the loading and the embedding, off the request threads
     */
    public SemanticRetriever(HelpCatalog catalog, EmbeddingSource source, Path cacheDir, Executor background) {
        this.catalog = catalog;
        this.source = source;
        this.cacheDir = cacheDir;
        this.background = background;
        this.state = source == null ? State.OFF : State.LOADING;
        if (source == null) {
            reason = "no embedding model is configured";
        }
    }

    /** Opens the model and embeds the passages, in the background. Called once the application is ready. */
    public void start() {
        if (source != null) {
            refreshInBackground();
        }
    }

    public State state() {
        return state;
    }

    public String reason() {
        return reason;
    }

    public String modelName() {
        return source == null ? "none" : source.name();
    }

    public int passages() {
        Index current = index;
        return current == null ? 0 : current.entries().size();
    }

    @Override
    public List<Ranked> retrieve(String question, int limit) {
        if (state == State.FAILED && System.currentTimeMillis() - failedAt > RETRY.toMillis()) {
            refreshInBackground();
        }
        Index current = index;
        if (state != State.READY || current == null || question == null || question.isBlank() || limit <= 0) {
            return List.of();
        }
        if (current.fingerprint() != fingerprint(catalog.pages())) {
            refreshInBackground();
        }
        float[] asked;
        try {
            asked = normalized(model.embed(List.of(question)).getFirst());
        } catch (RuntimeException failed) {
            log.warn("The help search's embedding model did not answer; keywords answer alone", failed);
            failed("the embedding model stopped answering: " + failed.getMessage());
            return List.of();
        }
        List<Ranked> ranked = new ArrayList<>();
        for (Entry entry : current.entries()) {
            double similarity = dot(asked, entry.vector());
            if (similarity >= MIN_SIMILARITY) {
                ranked.add(new Ranked(entry.passage(), similarity));
            }
        }
        ranked.sort(Comparator.comparingDouble(Ranked::score).reversed()
                .thenComparing(scored -> scored.passage().key()));
        return ranked.size() > limit ? List.copyOf(ranked.subList(0, limit)) : List.copyOf(ranked);
    }

    private void refreshInBackground() {
        if (!working.compareAndSet(false, true)) {
            return;
        }
        background.execute(() -> {
            try {
                if (model == null) {
                    model = source.open();
                }
                List<HelpPage> pages = catalog.pages();
                index = build(fingerprint(pages), pages);
                reason = "";
                state = State.READY;
                log.info("The help search finds by meaning too: {} passages embedded with {}", passages(), source.name());
            } catch (Exception | LinkageError failed) {
                log.warn("The help search could not use its embedding model; keywords answer alone", failed);
                model = null;
                failed(failed.getMessage() == null ? failed.getClass().getSimpleName() : failed.getMessage());
            } finally {
                working.set(false);
            }
        });
    }

    private void failed(String why) {
        reason = why;
        failedAt = System.currentTimeMillis();
        state = State.FAILED;
    }

    private Index build(long fingerprint, List<HelpPage> pages) throws IOException {
        Map<String, float[]> cached = readCache();
        List<HelpPassage> passages = new ArrayList<>();
        pages.forEach(page -> passages.addAll(HelpPassages.of(page)));
        List<String> keys = new ArrayList<>();
        List<String> missingKeys = new ArrayList<>();
        List<String> missingTexts = new ArrayList<>();
        for (HelpPassage passage : passages) {
            String text = embedded(passage);
            String key = hash(text);
            keys.add(key);
            if (!cached.containsKey(key) && !missingKeys.contains(key)) {
                missingKeys.add(key);
                missingTexts.add(text);
            }
        }
        for (int start = 0; start < missingTexts.size(); start += BATCH) {
            List<String> batch = missingTexts.subList(start, Math.min(start + BATCH, missingTexts.size()));
            List<float[]> vectors = model.embed(batch);
            for (int i = 0; i < batch.size(); i++) {
                cached.put(missingKeys.get(start + i), normalized(vectors.get(i)));
            }
        }
        List<Entry> entries = new ArrayList<>();
        Map<String, float[]> used = new HashMap<>();
        for (int i = 0; i < passages.size(); i++) {
            float[] vector = cached.get(keys.get(i));
            used.put(keys.get(i), vector);
            entries.add(new Entry(passages.get(i), vector));
        }
        if (!missingKeys.isEmpty()) {
            writeCache(used);
        }
        return new Index(fingerprint, entries);
    }

    /** What is embedded for a passage: where it is, the page's description, and the start of its text. */
    static String embedded(HelpPassage passage) {
        String text = passage.heading() + "\n" + passage.description() + "\n" + passage.text();
        return text.length() > MAX_TEXT ? text.substring(0, MAX_TEXT) : text;
    }

    Path cacheFile() {
        return cacheDir.resolve("help-vectors-" + modelName() + ".bin");
    }

    private Map<String, float[]> readCache() {
        Map<String, float[]> vectors = new HashMap<>();
        Path file = cacheFile();
        if (!Files.exists(file)) {
            return vectors;
        }
        try (InputStream raw = Files.newInputStream(file); DataInputStream in = new DataInputStream(raw)) {
            int count = in.readInt();
            for (int n = 0; n < count; n++) {
                String key = in.readUTF();
                float[] vector = new float[in.readInt()];
                for (int i = 0; i < vector.length; i++) {
                    vector[i] = in.readFloat();
                }
                vectors.put(key, vector);
            }
        } catch (IOException unreadable) {
            log.info("The help search's saved vectors could not be read, so they are made again: {}", unreadable.toString());
            vectors.clear();
        }
        return vectors;
    }

    private void writeCache(Map<String, float[]> vectors) {
        try {
            Files.createDirectories(cacheDir);
            Path partial = Files.createTempFile(cacheDir, "help-vectors", ".part");
            try (OutputStream raw = Files.newOutputStream(partial); DataOutputStream out = new DataOutputStream(raw)) {
                out.writeInt(vectors.size());
                for (Map.Entry<String, float[]> entry : vectors.entrySet()) {
                    out.writeUTF(entry.getKey());
                    out.writeInt(entry.getValue().length);
                    for (float value : entry.getValue()) {
                        out.writeFloat(value);
                    }
                }
            }
            Files.move(partial, cacheFile(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException unwritable) {
            log.info("The help search's vectors could not be saved; they will be made again next time: {}",
                    unwritable.toString());
        }
    }

    static long fingerprint(List<HelpPage> pages) {
        long hash = pages.size();
        for (HelpPage page : pages) {
            hash = 31 * hash + page.section().hashCode();
            hash = 31 * hash + page.slug().hashCode();
            hash = 31 * hash + page.markdown().hashCode();
        }
        return hash;
    }

    private static String hash(String text) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    static float[] normalized(float[] vector) {
        double length = 0;
        for (float value : vector) {
            length += value * value;
        }
        length = Math.sqrt(length);
        float[] unit = new float[vector.length];
        for (int i = 0; i < vector.length; i++) {
            unit[i] = length == 0 ? 0 : (float) (vector[i] / length);
        }
        return unit;
    }

    private static double dot(float[] a, float[] b) {
        double sum = 0;
        for (int i = 0; i < Math.min(a.length, b.length); i++) {
            sum += a[i] * b[i];
        }
        return sum;
    }

    private record Entry(HelpPassage passage, float[] vector) {
    }

    private record Index(long fingerprint, List<Entry> entries) {
    }
}
