package com.addf.backend.armature.stream;

import static com.addf.backend.armature.problem.ProblemAssertions.expectProblem;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import com.addf.backend.armature.demo.DemoScenario;
import com.addf.backend.armature.demo.DemoStep;
import com.addf.backend.armature.identity.SignedInClients;
import com.addf.backend.armature.problem.ProblemType;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code /eventStream} (SPEC-INC-04, 04c) over a real connection: pushed and polled data changes arrive as
 * thin events with links, a reconnect replays what was missed, and only someone who may read the board
 * can follow it.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.ai.ollama.init.pull-model-strategy=never", "armature.datasource.allowed-hosts=127.0.0.1",
        "armature.datasource.poll-tick-ms=200" })
class EventStreamTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    /** One parsed SSE frame. */
    record Frame(String id, String event, JsonNode data) {
    }

    @LocalServerPort
    private int port;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private DemoScenario scenario;

    @Autowired
    private EventStreamController controller;

    private SignedInClients signedIn;
    private RestTestClient alice;
    private String token;
    private final List<Thread> readers = new ArrayList<>();

    @BeforeEach
    void signIn() {
        signedIn = new SignedInClients(context);
        alice = signedIn.as(SignedInClients.ALICE);
        token = signedIn.token(SignedInClients.ALICE);
    }

    @AfterEach
    void cleanUp() {
        readers.forEach(Thread::interrupt);
        scenario.move(DemoStep.NORMAL);
    }

    @Test
    void aSlowdownReachesTheBoardAsOneNoticePerChangedGadgetAndAReconnectReplaysIt() throws Exception {
        String board = body(alice.get().uri("/board?title=Customer services").exchange()).get(0).get("id").asString();
        Map<String, String> titles = new HashMap<>();
        body(alice.get().uri("/gadgetInstance?board.id={id}", board).exchange())
                .forEach(gadget -> titles.put(gadget.get("id").asString(), gadget.get("title").asString()));

        BlockingQueue<Frame> frames = open(board, null);
        alice.post().uri("/demo/scenario/slowdown").exchange().expectStatus().isOk();

        List<Frame> changes = take(frames, 3);
        assertThat(changes).extracting(Frame::event).containsOnly("gadget.data.changed");
        assertThat(changes.stream().map(frame -> titles.get(frame.data().get("gadgetInstance").get("id").asString())))
                .containsExactlyInAnyOrder("Site speed", "Visitors by day (thousands)", "Servers");
        Frame first = changes.getFirst();
        assertThat(first.data().get("_links").get("data").get("href").asString())
                .isEqualTo(first.data().get("gadgetInstance").get("href").asString() + "/data");

        List<Frame> replayed = take(open(board, first.id()), 2);
        assertThat(replayed).extracting(Frame::id).containsExactly(changes.get(1).id(), changes.get(2).id());

        assertThat(take(open(board, "999999999"), 1).getFirst().event()).isEqualTo("reset");
    }

    @Test
    void aPolledSourceIsReadByTheServerAndAChangedValueIsReported() throws Exception {
        AtomicReference<String> answer = new AtomicReference<>("[1]");
        HttpServer service = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        service.createContext("/count", exchange -> {
            byte[] bytes = answer.get().getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        service.start();
        try {
            String endpoint = body(signedIn.as(SignedInClients.ERIN).post().uri("/api/endpoints").contentType(MediaType.APPLICATION_JSON)
                    .body("{\"name\":\"Counter\",\"address\":\"http://127.0.0.1:" + service.getAddress().getPort()
                            + "\",\"authType\":\"none\"}").exchange()).get("id").asString();
            JsonNode board = body(alice.post().uri("/board").contentType(MediaType.APPLICATION_JSON)
                    .body("{\"title\":\"Polled\",\"rows\":[{\"structure\":\"one_col\"}]}").exchange());
            String gadget = body(alice.post().uri("/gadgetInstance").contentType(MediaType.APPLICATION_JSON)
                    .body("{\"@type\":\"NumberCardComponent\",\"board\":{\"id\":\"" + board.get("id").asString()
                            + "\"},\"row\":{\"id\":\"" + board.get("rows").get(0).get("id").asString()
                            + "\"},\"properties\":{\"dataSource\":{\"@type\":\"RestSource\",\"endpoint\":{\"id\":\""
                            + endpoint + "\"},\"path\":\"/count\",\"updateMode\":\"poll\",\"pollSeconds\":5}}}")
                    .exchange()).get("id").asString();

            BlockingQueue<Frame> frames = open(board.get("id").asString(), null);
            Thread.sleep(1500);
            answer.set("[2]");
            Frame changed = take(frames, 1, 15).getFirst();
            assertThat(changed.event()).isEqualTo("gadget.data.changed");
            assertThat(changed.data().get("gadgetInstance").get("id").asString()).isEqualTo(gadget);

            // A source that stops answering is reported too, and so is one that answers the same value again.
            answer.set("not JSON");
            assertThat(take(frames, 1, 15).getFirst().event()).isEqualTo("gadget.data.changed");
            answer.set("[2]");
            assertThat(take(frames, 1, 15).getFirst().event()).isEqualTo("gadget.data.changed");
        } finally {
            service.stop(0);
        }
    }

    @Test
    void someoneWhoCannotReadTheBoardCannotFollowIt() {
        String board = body(alice.get().uri("/board?title=Customer services").exchange()).get(0).get("id").asString();
        expectProblem(signedIn.as(SignedInClients.CAROL).get().uri("/eventStream?board={id}", board).exchange(),
                ProblemType.RESOURCE_NOT_FOUND);
        signedIn.anonymous().get().uri("/eventStream?board={id}", board).exchange().expectStatus().isUnauthorized();
    }

    @Test
    void shuttingDownEndsOpenStreamsSoTheServerDoesNotWaitForThem() throws Exception {
        String board = body(alice.get().uri("/board?title=Customer services").exchange()).get(0).get("id").asString();
        BlockingQueue<Frame> frames = open(board, "999999999");
        assertThat(take(frames, 1).getFirst().event()).isEqualTo("reset");
        Thread reader = readers.getLast();
        assertThat(controller.openStreams()).isPositive();

        controller.endOpenStreams();

        assertThat(reader.join(Duration.ofSeconds(5))).as("the stream ended").isTrue();
        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (controller.openStreams() > 0 && System.nanoTime() < deadline) {
            Thread.sleep(50);
        }
        assertThat(controller.openStreams()).isZero();
    }

    /** Opens the stream on a real connection and collects its frames on a thread of its own. */
    private BlockingQueue<Frame> open(String board, String lastEventId) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/eventStream?board=" + board))
                .header("Authorization", "Bearer " + token).header("Accept", "text/event-stream");
        if (lastEventId != null) {
            request.header("Last-Event-ID", lastEventId);
        }
        HttpResponse<java.io.InputStream> response = HttpClient.newHttpClient().send(request.build(),
                HttpResponse.BodyHandlers.ofInputStream());
        assertThat(response.statusCode()).isEqualTo(200);
        BlockingQueue<Frame> frames = new LinkedBlockingQueue<>();
        Thread reader = Thread.ofVirtual().start(() -> read(response.body(), frames));
        readers.add(reader);
        return frames;
    }

    private static void read(java.io.InputStream stream, BlockingQueue<Frame> frames) {
        try (BufferedReader lines = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String id = null;
            String event = null;
            StringBuilder data = new StringBuilder();
            for (String line = lines.readLine(); line != null; line = lines.readLine()) {
                if (line.isEmpty()) {
                    if (event != null) {
                        frames.add(new Frame(id, event, JSON.readTree(data.toString())));
                    }
                    id = null;
                    event = null;
                    data.setLength(0);
                } else if (line.startsWith("id:")) {
                    id = line.substring(3).trim();
                } else if (line.startsWith("event:")) {
                    event = line.substring(6).trim();
                } else if (line.startsWith("data:")) {
                    data.append(line.substring(5).trim());
                }
            }
        } catch (IOException e) {
            // The test ended and closed the stream.
        }
    }

    private static List<Frame> take(BlockingQueue<Frame> frames, int count) throws InterruptedException {
        return take(frames, count, 5);
    }

    private static List<Frame> take(BlockingQueue<Frame> frames, int count, int seconds) throws InterruptedException {
        List<Frame> taken = new ArrayList<>();
        long deadline = System.nanoTime() + Duration.ofSeconds(seconds).toNanos();
        while (taken.size() < count) {
            Frame frame = frames.poll(deadline - System.nanoTime(), TimeUnit.NANOSECONDS);
            assertThat(frame).as("frame %d of %d within %d s", taken.size() + 1, count, seconds).isNotNull();
            taken.add(frame);
        }
        return taken;
    }

    private static JsonNode body(RestTestClient.ResponseSpec response) {
        return JSON.readTree(response.expectBody(String.class).returnResult().getResponseBody());
    }
}
