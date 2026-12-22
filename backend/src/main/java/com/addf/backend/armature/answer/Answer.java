package com.addf.backend.armature.answer;

import java.time.Instant;

import org.jmolecules.ddd.annotation.AggregateRoot;
import org.jmolecules.ddd.annotation.Identity;
import tools.jackson.databind.JsonNode;

/**
 * Something the assistant answered with data (SPEC-INC-05, 05a): the question in the person's words,
 * the gadget that shows the answer, and the data as it was when the question was answered. Immutable: an
 * answer is a record of what was said; keeping it current is what pinning is for (05b).
 *
 * @param authorId the person who asked; nobody else can read it (as compositions, SPEC-INC-03 decision 6)
 * @param value the data source's shaped data when the question was answered
 */
@AggregateRoot
public record Answer(@Identity String id, String organizationId, String authorId, String question,
        AnswerGadget gadget, JsonNode value, Instant answeredAt) {
}
