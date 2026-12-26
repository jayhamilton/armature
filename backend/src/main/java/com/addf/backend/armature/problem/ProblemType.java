package com.addf.backend.armature.problem;

/**
 * The catalog of problem types the API can return. Each entry has a help page at
 * {@code docs/help/problems/<slug>.md} whose front matter repeats the title, status, and code;
 * {@code ProblemCatalogTest} fails if the two disagree or either is missing.
 *
 * <p>{@code title} never varies per occurrence (RFC 9457, section 3.1.3); the occurrence's own
 * explanation goes in {@code detail}. {@code code} is stable, for logs and support.
 *
 * <p>Add an entry with the {@code armature-add-problem-type} skill, which also writes the help page
 * and a test that produces the problem.
 */
public enum ProblemType {

    RESOURCE_NOT_FOUND("resource-not-found", "The resource does not exist", 404, "ARM-RES-404-NOT-FOUND"),
    INVALID_QUERY("invalid-query", "The query cannot be applied", 400, "ARM-QUERY-400-INVALID"),
    INVALID_REQUEST("invalid-request", "The request is not valid", 400, "ARM-REQ-400-INVALID"),
    INVALID_PATCH("invalid-patch", "The patch cannot be applied", 422, "ARM-PATCH-422-INVALID"),
    METHOD_NOT_ALLOWED("method-not-allowed", "This method is not allowed here", 405, "ARM-METHOD-405-NOT-ALLOWED"),
    NOT_ACCEPTABLE("not-acceptable", "No acceptable representation", 406, "ARM-MEDIA-406-NOT-ACCEPTABLE"),
    UNSUPPORTED_MEDIA_TYPE("unsupported-media-type", "The media type is not supported", 415,
            "ARM-MEDIA-415-UNSUPPORTED"),
    PRECONDITION_REQUIRED("precondition-required", "This change needs the version you last saw", 428,
            "ARM-REQ-428-PRECONDITION-REQUIRED"),
    BOARD_VERSION_CONFLICT("board-version-conflict", "The board changed since you last read it", 412,
            "ARM-BOARD-412-VERSION-CONFLICT"),
    AUTHENTICATION_REQUIRED("authentication-required", "Sign in to use this resource", 401,
            "ARM-AUTH-401-AUTHENTICATION-REQUIRED"),
    NOT_PERMITTED("not-permitted", "You may not do this", 403, "ARM-AUTH-403-NOT-PERMITTED"),
    ALREADY_SHARED("already-shared", "The board is already shared with this person", 409,
            "ARM-SHARE-409-ALREADY-SHARED"),
    BOARD_READ_ONLY("board-read-only", "This board cannot be changed in its current state", 409,
            "ARM-BOARD-409-READ-ONLY"),
    TRANSITION_NOT_ALLOWED("transition-not-allowed", "This change is not allowed in the current state", 409,
            "ARM-LIFECYCLE-409-NOT-ALLOWED"),
    COMPOSITION_OUT_OF_DATE("composition-out-of-date", "The board changed after this composition was proposed", 409,
            "ARM-COMPOSITION-409-OUT-OF-DATE"),
    DATA_SOURCE_INVALID("data-source-invalid", "The gadget's data source cannot be used", 422,
            "ARM-DATA-422-SOURCE-INVALID"),
    DATA_SOURCE_UNAVAILABLE("data-source-unavailable", "The data source did not answer", 502,
            "ARM-DATA-502-SOURCE-UNAVAILABLE"),
    ANSWER_ALREADY_PINNED("answer-already-pinned", "This answer is already pinned", 409, "ARM-ANSWER-409-PINNED"),
    CAPABILITY_MANIFEST_INVALID("capability-manifest-invalid", "The capability manifest is not valid", 422,
            "ARM-CAPABILITY-422-MANIFEST-INVALID"),
    CAPABILITY_INCOMPATIBLE("capability-incompatible", "The capability needs another version of Armature", 422,
            "ARM-CAPABILITY-422-INCOMPATIBLE"),
    CAPABILITY_ALREADY_REGISTERED("capability-already-registered", "A capability with this id is already registered",
            409, "ARM-CAPABILITY-409-ALREADY-REGISTERED"),
    CAPABILITY_UNAVAILABLE("capability-unavailable", "The capability behind this is not available", 503,
            "ARM-CAPABILITY-503-UNAVAILABLE"),
    COMMAND_NOT_OFFERED("command-not-offered", "This command is not offered here now", 409,
            "ARM-COMMAND-409-NOT-OFFERED"),
    COMMAND_FAILED("command-failed", "The service did not carry out the command", 502, "ARM-COMMAND-502-FAILED"),
    MCP_SERVER_UNAVAILABLE("mcp-server-unavailable", "The MCP server did not answer", 502, "ARM-MCP-502-UNAVAILABLE"),
    APP_TOOL_NOT_ALLOWED("app-tool-not-allowed", "The app may not call this tool", 403, "ARM-APP-403-TOOL-NOT-ALLOWED"),
    DELEGATION_REQUIRED("delegation-required", "Only an agent acting for a person may call this", 403,
            "ARM-A2A-403-DELEGATION-REQUIRED"),
    WEBHOOK_SIGNATURE_INVALID("webhook-signature-invalid", "The webhook call is not signed by a known sender", 401,
            "ARM-WEBHOOK-401-SIGNATURE"),
    INTERNAL_ERROR("internal-error", "Something went wrong on our side", 500, "ARM-500-INTERNAL");

    /** Where problem types are identified, whoever runs Armature (plan, "Problem type URIs"). */
    public static final String TYPE_BASE = "https://jayhamilton.github.io/armature/problems/";

    /** Where this deployment serves its own copy of each help page. */
    public static final String HELP_BASE = "/help/problems/";

    private final String slug;
    private final String title;
    private final int status;
    private final String code;

    ProblemType(String slug, String title, int status, String code) {
        this.slug = slug;
        this.title = title;
        this.status = status;
        this.code = code;
    }

    public String slug() {
        return slug;
    }

    public String title() {
        return title;
    }

    public int status() {
        return status;
    }

    public String code() {
        return code;
    }

    /** The permanent identifier, for example {@code https://jayhamilton.github.io/armature/problems/invalid-query}. */
    public String typeUri() {
        return TYPE_BASE + slug;
    }

    /** This deployment's help page, for example {@code /help/problems/invalid-query}. */
    public String helpHref() {
        return HELP_BASE + slug;
    }
}
