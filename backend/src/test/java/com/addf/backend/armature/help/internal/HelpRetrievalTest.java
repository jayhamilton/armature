package com.addf.backend.armature.help.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.addf.backend.armature.help.HelpRetriever;
import com.addf.backend.armature.help.HelpRetriever.Ranked;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The keyword half of the help search against fixed questions (SPEC-INC-18, 18a): {@code help/retrieval/questions.json}
 * holds questions worded like the guide ({@code plain}), worded unlike it on purpose ({@code paraphrase}), and ones the
 * guide does not answer ({@code uncovered}). A question is answered when one of the top three passages is one it
 * expects. Runs in every build with no model. The numbers go to {@code target/help-retrieval/keyword.md}, and
 * {@code docs/agent/help-retrieval.md} keeps them.
 */
class HelpRetrievalTest {

    static final int TOP = 3;

    @Test
    void theKeywordSearchAnswersMostPlainlyWordedQuestions() throws IOException {
        Results results = run(HelpFixtures.keyword(), "keyword");

        assertThat(results.rate("plain")).as("plain questions answered in the top %d", TOP).isGreaterThanOrEqualTo(0.8);
        assertThat(results.strongUncovered()).as("questions the guide does not answer, with a strong passage").isZero();
    }

    static Results run(HelpRetriever retriever, String label) throws IOException {
        Results results = new Results();
        for (JsonNode question : questions()) {
            List<Ranked> top = retriever.retrieve(question.get("question").asString(), TOP);
            List<String> expected = new ArrayList<>();
            question.get("expect").forEach(key -> expected.add(key.asString()));
            boolean answered = top.stream().anyMatch(ranked -> expected.stream().anyMatch(key -> key.contains("#")
                    ? key.equals(ranked.passage().key()) : key.equals(ranked.passage().page())));
            results.add(new Result(question.get("id").asString(), question.get("group").asString(),
                    question.get("question").asString(), expected, top, answered));
        }
        results.write(Path.of("target", "help-retrieval", label + ".md"), label);
        return results;
    }

    static List<JsonNode> questions() throws IOException {
        try (InputStream in = HelpRetrievalTest.class.getResourceAsStream("/help/retrieval/questions.json")) {
            List<JsonNode> list = new ArrayList<>();
            JsonMapper.shared().readTree(in).get("questions").forEach(list::add);
            return list;
        }
    }

    record Result(String id, String group, String question, List<String> expected, List<Ranked> top,
            boolean answered) {

        boolean firstRight() {
            String key = top.getFirst().passage().key();
            String page = top.getFirst().passage().page();
            return expected.stream().anyMatch(want -> want.contains("#") ? want.equals(key) : want.equals(page));
        }
    }

    static final class Results {

        final List<Result> all = new ArrayList<>();

        void add(Result result) {
            all.add(result);
        }

        double rate(String group) {
            List<Result> in = all.stream().filter(result -> result.group().equals(group)).toList();
            return in.isEmpty() ? 0 : (double) in.stream().filter(Result::answered).count() / in.size();
        }

        long count(String group) {
            return all.stream().filter(result -> result.group().equals(group)).count();
        }

        /** Questions whose first passage is strong: right, then wrong. */
        long strongRight() {
            return all.stream().filter(r -> !r.group().equals("uncovered") && !r.top().isEmpty()
                    && r.top().getFirst().strong() && r.firstRight()).count();
        }

        long strongWrong() {
            return all.stream().filter(r -> !r.group().equals("uncovered") && !r.top().isEmpty()
                    && r.top().getFirst().strong() && !r.firstRight()).count();
        }

        long strongUncovered() {
            return all.stream().filter(r -> r.group().equals("uncovered") && !r.top().isEmpty()
                    && r.top().getFirst().strong()).count();
        }

        long answered(String group) {
            return all.stream().filter(result -> result.group().equals(group) && result.answered()).count();
        }

        void write(Path file, String label) throws IOException {
            StringBuilder md = new StringBuilder("# Help retrieval: " + label + "\n\n| Group | Answered in the top "
                    + TOP + " |\n| --- | --- |\n");
            for (String group : List.of("plain", "paraphrase")) {
                md.append("| ").append(group).append(" | ").append(answered(group)).append(" of ").append(count(group))
                        .append(String.format(Locale.ROOT, " (%.0f%%)", 100 * rate(group))).append(" |\n");
            }
            md.append("\nFirst passage strong (it would go in the assistant's prompt): ").append(strongRight())
                    .append(" right, ").append(strongWrong()).append(" wrong, ").append(strongUncovered())
                    .append(" for questions the guide does not answer.\n");
            md.append("\n## Misses\n\n");
            all.stream().filter(result -> !result.group().equals("uncovered") && !result.answered())
                    .forEach(result -> md.append("- ").append(result.id()).append(": ").append(result.question())
                            .append(" (wanted ").append(result.expected()).append(", got ")
                            .append(result.top().stream().map(ranked -> ranked.passage().key()).toList()).append(")\n"));
            md.append("\n## Questions the guide does not answer: best score\n\n");
            all.stream().filter(result -> result.group().equals("uncovered"))
                    .forEach(result -> md.append("- ").append(result.question()).append(": ")
                            .append(result.top().isEmpty() ? "nothing found" : String.format(Locale.ROOT, "%.2f (%s)",
                                    result.top().getFirst().score(), result.top().getFirst().passage().key()))
                            .append("\n"));
            md.append("\n## Answered questions: best score\n\n");
            all.stream().filter(Result::answered).forEach(result -> md.append("- ").append(result.id()).append(": ")
                    .append(String.format(Locale.ROOT, "%.2f", result.top().getFirst().score())).append("\n"));
            Files.createDirectories(file.getParent());
            Files.writeString(file, md);
        }
    }
}
