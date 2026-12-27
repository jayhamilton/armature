package com.addf.backend.armature.capability;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

import org.springframework.core.io.Resource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Reads a manifest from a capability folder, as {@code capabilities/<id>/} keeps it (SPEC-INC-06, decision 12):
 * {@code manifest.json} with its help pages and skills beside it, each named by a {@code path} relative to the folder.
 * Each path is replaced by the page's {@code markdown}, so what is registered carries its pages inline, as a
 * manifest sent over HTTP must. A path that leaves the folder is left as it is, for the validator to refuse.
 */
public final class CapabilityFolder {

    private CapabilityFolder() {
    }

    /** The manifest in {@code manifest}, with every help page and skill beside it inlined. */
    public static JsonNode read(Resource manifest, JsonMapper json) {
        JsonNode document;
        try (InputStream in = manifest.getInputStream()) {
            document = json.readTree(in);
        } catch (IOException unreadable) {
            throw new UncheckedIOException(unreadable);
        }
        inline(document.path("contributes").path("help"), manifest);
        inline(document.path("contributes").path("skills"), manifest);
        return document;
    }

    private static void inline(JsonNode pages, Resource manifest) {
        if (pages.isArray()) {
            for (JsonNode page : pages) {
                String path = page.path("path").asString("");
                if (page instanceof ObjectNode object && !path.isEmpty() && !path.startsWith("/") && !path.contains("..")) {
                    object.put("markdown", markdown(manifest, path));
                    object.remove("path");
                }
            }
        }
    }

    private static String markdown(Resource manifest, String path) {
        try (InputStream in = manifest.createRelative(path).getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException unreadable) {
            throw new UncheckedIOException("The file '" + path + "' beside " + manifest.getDescription()
                    + " cannot be read.", unreadable);
        }
    }
}
