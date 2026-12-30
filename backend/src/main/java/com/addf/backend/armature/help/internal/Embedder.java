package com.addf.backend.armature.help.internal;

import java.util.List;

/** Turns texts into embeddings: one list of numbers per text, placing it by what it means (SPEC-INC-18, 18b). */
@FunctionalInterface
interface Embedder {

    List<float[]> embed(List<String> texts);
}
