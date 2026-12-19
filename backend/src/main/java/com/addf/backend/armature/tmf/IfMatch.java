package com.addf.backend.armature.tmf;

import java.util.ArrayList;
import java.util.List;

import com.addf.backend.armature.problem.FieldProblem;
import com.addf.backend.armature.problem.InvalidRequestException;
import com.addf.backend.armature.problem.PreconditionRequiredException;

/**
 * A request's {@code If-Match} header (RFC 9110, section 13.1.1): the entity tags of the copy the
 * client changed, or {@code *} for "whatever is there now".
 *
 * <p>Armature's entity tags are strong and opaque to the client (for a board, its {@code version}
 * in quotes, see {@link #etag(long)}). {@code If-Match} uses the strong comparison, so a weak tag
 * ({@code W/"5"}) never matches.
 */
public final class IfMatch {

    /** The {@code If-Match} header name. */
    public static final String HEADER = "If-Match";

    private static final IfMatch ABSENT = new IfMatch(false, List.of());
    private static final IfMatch ANY = new IfMatch(true, List.of());

    private final boolean any;
    private final List<String> tags;

    private IfMatch(boolean any, List<String> tags) {
        this.any = any;
        this.tags = List.copyOf(tags);
    }

    /** The strong entity tag for a version, quotes included: {@code "5"}. */
    public static String etag(long version) {
        return "\"" + version + "\"";
    }

    /** Parses the header; a missing or blank header gives {@link #isAbsent() an absent condition}. */
    public static IfMatch parse(String header) {
        if (header == null || header.isBlank()) {
            return ABSENT;
        }
        if (header.trim().equals("*")) {
            return ANY;
        }
        List<String> tags = new ArrayList<>();
        for (String part : header.split(",")) {
            String tag = part.trim();
            if (tag.startsWith("W/")) {
                // A weak tag never matches under the strong comparison, but it is not a malformed header.
                tags.add(tag);
                continue;
            }
            if (tag.length() < 2 || !tag.startsWith("\"") || !tag.endsWith("\"")) {
                throw new InvalidRequestException(List.of(new FieldProblem("/headers/If-Match",
                        "an entity tag is quoted, for example If-Match: \"5\"; '" + tag + "' is not.")));
            }
            tags.add(tag);
        }
        return new IfMatch(false, tags);
    }

    /**
     * Parses a header the request cannot do without.
     *
     * @param resourceType named in the problem, for example {@code board}
     * @throws PreconditionRequiredException when the header is missing
     */
    public static IfMatch required(String header, String resourceType) {
        IfMatch ifMatch = parse(header);
        if (ifMatch.isAbsent()) {
            throw new PreconditionRequiredException(resourceType);
        }
        return ifMatch;
    }

    /** No header was sent. */
    public boolean isAbsent() {
        return !any && tags.isEmpty();
    }

    /** {@code If-Match: *}. */
    public boolean isAny() {
        return any;
    }

    /** Whether a resource whose entity tag is {@code currentTag} meets this condition. */
    public boolean matches(String currentTag) {
        return isAbsent() || any || tags.contains(currentTag);
    }
}
