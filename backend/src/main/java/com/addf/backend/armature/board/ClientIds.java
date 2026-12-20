package com.addf.backend.armature.board;

import java.util.List;
import java.util.UUID;

import com.addf.backend.armature.problem.FieldProblem;
import com.addf.backend.armature.problem.InvalidRequestException;

/**
 * Ids a client may choose for what it creates (INC-01d1, SPEC-INC-01d decision 2). A local first
 * client names a board, row, or gadget instance when it makes it offline, so its local copy and its
 * queued requests never have to be renamed, and sending the same create twice is harmless.
 */
final class ClientIds {

    private ClientIds() {
    }

    /**
     * The id the client chose, if it is a UUID, or a new one when it chose none.
     *
     * @param pointer where the id sits in the request body, for the problem
     * @throws InvalidRequestException when the id is not a UUID
     */
    static String chosenOrNew(String id, String pointer) {
        if (id == null) {
            return UUID.randomUUID().toString();
        }
        try {
            return UUID.fromString(id).toString().equals(id.toLowerCase()) ? id.toLowerCase() : reject(pointer);
        } catch (IllegalArgumentException notAUuid) {
            return reject(pointer);
        }
    }

    /** The id is a UUID, but something the caller cannot reuse already has it. */
    static InvalidRequestException inUse(String pointer) {
        return new InvalidRequestException(List.of(new FieldProblem(pointer,
                "this id is already in use; choose a new UUID, or leave id out to have one chosen.")));
    }

    private static String reject(String pointer) {
        throw new InvalidRequestException(List.of(new FieldProblem(pointer,
                "an id you choose must be a UUID, such as 3f2504e0-4f89-41d3-9a0c-0305e82c3301.")));
    }
}
