package com.addf.backend.armature.channel;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.json.JsonMapper;

/**
 * Every renderer against golden files (SPEC-INC-09, 09c and 09d): what each channel would send for the demo's
 * notices, kept in {@code src/test/resources/channel/golden}, so a change in a format is a change a reviewer reads.
 * Run with {@code -Dgolden.write=true} to rewrite them after a deliberate change. Each rendering keeps the link home,
 * and SMS stays within one message.
 */
class ChannelRenderingTest {

    static final Path GOLDEN = Path.of("src/test/resources/channel/golden");
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final List<ChannelRenderer> RENDERERS = List.of(new Renderers.Email(), new Renderers.Sms(),
            new Renderers.Teams(JSON), new Renderers.Slack(JSON), new Renderers.InApp());

    /** The answer change notice the Hosting slowdown sends Alice. */
    static final Notice ANSWER_CHANGED = new Notice("answer.changed", Notice.Urgency.NORMAL, "Your pinned answer changed",
            "\u201cHow is my site doing?\u201d now reads Slow.", List.of(new Notice.Item("Online store", "Slow")),
            new Notice.Link("https://armature.example.com/board/4b8f0a52", "Open Pinned answers"));

    /** The Monday digest of Alice's Customer services board during the slowdown. */
    static final Notice DIGEST = new Notice("digest", Notice.Urgency.NORMAL, "Customer services: your weekly digest",
            "Customer services is PUBLISHED. Here is what each gadget shows now.", List.of(
                    new Notice.Item("Site speed", "Slow"),
                    new Notice.Item("Visitors by day (thousands)", "latest 21.7 (Dec 8), 9 points"),
                    new Notice.Item("Servers", "5 rows"),
                    new Notice.Item("Charges by service (USD)", "4 rows")),
            new Notice.Link("https://armature.example.com/board/7c1d2e3f", "Open Customer services"));

    static Stream<Arguments> renderings() {
        return Stream.of("answer-changed", "digest").flatMap(name -> RENDERERS.stream()
                .map(renderer -> Arguments.of(name, renderer)));
    }

    @ParameterizedTest(name = "{0} on {1}")
    @MethodSource("renderings")
    void theRenderingMatchesItsGoldenFile(String name, ChannelRenderer renderer) throws IOException {
        Notice notice = name.equals("digest") ? DIGEST : ANSWER_CHANGED;
        Rendering rendering = renderer.render(notice);
        String extension = rendering.mediaType().equals("application/json") ? "json"
                : rendering.mediaType().equals("text/html") ? "html" : "txt";
        Path golden = GOLDEN.resolve(name + "." + renderer.channel() + "." + extension);
        String body = extension.equals("json") ? JSON.writerWithDefaultPrettyPrinter()
                .writeValueAsString(JSON.readTree(rendering.body())) + "\n" : rendering.body();
        if (Boolean.getBoolean("golden.write")) {
            Files.writeString(golden, body);
        }

        assertThat(golden).as("golden file (run with -Dgolden.write=true to make it)").exists();
        String expected = Files.readString(golden).replace("\r\n", "\n");
        if (extension.equals("json")) {
            // Compared as JSON: the pretty printer writes the platform's line separator.
            assertThat(JSON.readTree(rendering.body())).isEqualTo(JSON.readTree(expected));
        } else {
            assertThat(body).isEqualTo(expected);
        }
        assertThat(rendering.body()).contains(notice.link().href());
        assertThat(rendering.text()).contains(notice.link().href());
        if (renderer.channel().equals("sms")) {
            assertThat(rendering.body().length()).isLessThanOrEqualTo(Channels.Sms.MAX_LENGTH);
        }
        if (renderer.channel().equals("email")) {
            assertThat(rendering.subject()).isEqualTo(notice.subject());
        }
    }
}
