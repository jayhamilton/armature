package com.addf.backend.armature.agent;

import java.util.List;
import java.util.regex.Pattern;

/**
 * What a message is about, as far as writing goes (SPEC-INC-15, 15a): words in a gadget that is there, or only which
 * gadgets there are and where. The model is offered {@code update_gadget} for the first, and reads a board without what
 * its gadgets say and show for the second: with either in every turn, a small model asked to add a gadget often wrote in
 * one, or answered a question, instead. The words decide, as they do for skills; the model still chooses its tools.
 */
final class WritingRequest {

    private static final Pattern WRITING = words("write|writes|written|writing|put|say|says|saying|describe|summari[sz]e|summary|shorten|"
            + "shorter|longer|reword|rewrite|rephrase|update|change|edit|set|fill|rename|translate|append|correct|fix");
    private static final Pattern REPLACING_WORDS = words("replace.*(text|words|content|title|subtitle|label)");
    private static final Pattern A_GADGET = words("gadget|widget|text|note|notes|title|subtitle|label");
    private static final Pattern SAID_BEFORE = words("it|that|this|them|those");

    private static final Pattern RESHAPING = words("add|put|place|move|remove|delete|get rid|build|create|make|change|replace|swap|rename|clear");
    private static final Pattern ASKING = words("describe|summari[sz]e|summary|explain|tell|show|what|which|why|how");

    private WritingRequest() {
    }

    static boolean is(AgentRequest request) {
        String message = request.message() == null ? "" : request.message();
        if (!WRITING.matcher(message).find() && !REPLACING_WORDS.matcher(message).find()) {
            return false;
        }
        return A_GADGET.matcher(message).find() || namesAGadget(message, request.boardGadgets())
                || request.history() != null && !request.history().isEmpty() && SAID_BEFORE.matcher(message).find();
    }

    /** Whether it only adds, moves, or removes gadgets, so that what they say and show does not matter. */
    static boolean onlyReshapes(AgentRequest request) {
        return request.message() != null && RESHAPING.matcher(request.message()).find()
                && !ASKING.matcher(request.message()).find() && !is(request);
    }

    private static boolean namesAGadget(String message, List<BoardGadgetEntry> gadgets) {
        return gadgets != null && gadgets.stream().map(BoardGadgetEntry::title)
                .anyMatch(title -> title != null && !title.isBlank() && words(Pattern.quote(title.strip())).matcher(message).find());
    }

    private static Pattern words(String any) {
        return Pattern.compile("(?<![\\p{L}\\p{N}])(" + any + ")(?![\\p{L}\\p{N}])", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }
}
