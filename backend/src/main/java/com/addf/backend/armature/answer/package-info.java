/**
 * Answers (INC-05): what the assistant answered with data, as {@code /answer} resources that outlive the
 * chat, so an answer can be read again, pinned to a board, and kept current. Answers read their data
 * through the {@code datasource} module, as the person who asked.
 */
@ApplicationModule(displayName = "Answer", allowedDependencies = { "board", "datasource", "identity", "lifecycle",
        "patterns", "problem", "tmf" })
package com.addf.backend.armature.answer;

import org.springframework.modulith.ApplicationModule;
