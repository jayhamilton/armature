package com.addf.backend.armature.agent;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.addf.backend.armature.help.HelpPassage;
import com.addf.backend.armature.help.HelpSearch;

/**
 * The help a turn is given before the model is asked (SPEC-INC-18, 18c), as a skill is: waiting for the model to decide
 * to search is the weak spot, since a small model often answers from what it already believes.
 *
 * <ul>
 *   <li><em>Ask the assistant</em> on a problem sends the problem's type URI: that problem's whole page is given.</li>
 *   <li>A question (it asks how, what, why, where, whether, or ends with a question mark) that is not a request to
 *       write in a gadget gets the search's strong passages, at most {@value #MOST}: named exactly, or agreed on by the
 *       keyword search and the search by meaning. A weak match is never given.</li>
 *   <li>Except a question about the person's own things ("Which of my boards are published?", "Is the store fast
 *       right now?"), or about what this Armature has installed or configured ("What capabilities are configured?",
 *       SPEC-INC-20), unless it asks how or why: a tool answers those, and help in the prompt would draw a small model
 *       away from calling it.</li>
 *   <li>Anything else gets nothing, and the model can still call {@code search_help}.</li>
 * </ul>
 */
final class HelpQuestion {

    static final int MOST = 2;
    /** The most of a passage the prompt carries. */
    static final int MAX_TEXT = 1_200;

    private static final Pattern THEIR_OWN = Pattern.compile(
            "\\b(my|mine|our|here|right now|currently|today|this (week|month|year)|configured|installed|connected|"
                    + "enabled|disabled|active|set up|(do|does) (you|we) have|give you)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern HOW_OR_WHY = Pattern.compile("^\\s*(how|why)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern PROBLEM = Pattern.compile("/problems/([a-z0-9]+(?:-[a-z0-9]+)*)");
    private static final Pattern ASKS = Pattern.compile(
            "^\\s*(how|what|what's|whats|why|where|when|which|who|can|could|does|do|is|are|should|will|would|"
                    + "i can't|i cannot|i can not)\\b.*", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    private HelpQuestion() {
    }

    /** The help to give this turn, or none. */
    static List<HelpPassage> help(AgentRequest request, HelpSearch search, boolean skillGiven) {
        String message = request.message() == null ? "" : request.message();
        Matcher problem = PROBLEM.matcher(message);
        if (problem.find()) {
            return search.page("problems", problem.group(1));
        }
        if (skillGiven || WritingRequest.is(request) || !asks(message)
                || (THEIR_OWN.matcher(message).find() && !HOW_OR_WHY.matcher(message).find())) {
            return List.of();
        }
        return search.strong(message, MOST);
    }

    static boolean asks(String message) {
        String text = message.strip();
        return text.endsWith("?") || ASKS.matcher(text).matches();
    }

    /** The help as the system prompt carries it, or nothing. */
    static String section(List<HelpPassage> help) {
        if (help.isEmpty()) {
            return "";
        }
        StringBuilder text = new StringBuilder("""


                Help that may answer this, from Armature's guides. Answer from it and link the section you use as
                [title](href). If it does not answer the question, say the guide does not cover it rather than guessing.
                """);
        for (HelpPassage passage : help) {
            String body = passage.text().length() > MAX_TEXT ? passage.text().substring(0, MAX_TEXT) + "..."
                    : passage.text();
            text.append("\n### ").append(passage.heading()).append(" (").append(passage.href()).append(")\n")
                    .append(body.strip()).append('\n');
        }
        return text.toString();
    }

}
