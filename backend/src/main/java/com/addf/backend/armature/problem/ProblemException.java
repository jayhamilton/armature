package com.addf.backend.armature.problem;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The base of every exception that reaches a client. It names its {@link ProblemType}, so the
 * mapping to RFC 9457 needs no table of exception classes: {@link ProblemAdvice} handles this one
 * class, and a new problem is a new subclass (or a new instance) with a new catalog entry.
 */
public class ProblemException extends RuntimeException {

    private final ProblemType type;
    private final List<FieldProblem> errors;
    private final Map<String, String> links;

    public ProblemException(ProblemType type, String detail) {
        this(type, detail, List.of());
    }

    public ProblemException(ProblemType type, String detail, List<FieldProblem> errors) {
        this(type, detail, errors, Map.of());
    }

    /**
     * @param links remediation links by relation name (for example {@code current}), added to the
     *        problem's {@code _links} beside {@code help}
     */
    public ProblemException(ProblemType type, String detail, List<FieldProblem> errors, Map<String, String> links) {
        super(detail);
        this.type = type;
        this.errors = List.copyOf(errors);
        this.links = Collections.unmodifiableMap(new LinkedHashMap<>(links));
    }

    public ProblemType type() {
        return type;
    }

    /** The occurrence's explanation, for a person; becomes the problem's {@code detail}. */
    public String detail() {
        return getMessage();
    }

    public List<FieldProblem> errors() {
        return errors;
    }

    /** Links that help the client recover, by relation name; empty for most problems. */
    public Map<String, String> links() {
        return links;
    }
}
