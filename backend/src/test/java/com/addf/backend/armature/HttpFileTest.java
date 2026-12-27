package com.addf.backend.armature;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Replays each walkthrough in {@code backend/http} ({@code board-resources.http}, and
 * {@code sharing.http} from INC-01c3, {@code board-composition.http} from INC-03a, {@code capabilities.http} from INC-06a, {@code a2a.http} from INC-08b,
 * {@code datasets.http} from INC-14b) against the application, request by request, and checks each
 * response's status against the request's {@code # @expect} comment. The files are the walkthroughs
 * a person runs by hand; this test keeps them true.
 *
 * <p>It understands the small part of the VS Code REST Client format the file uses: {@code ###}
 * separators, {@code @name = value} variables, {@code # @name} on a request, and references such
 * as {@code {{board.response.body.$.id}}} or {@code {{found.response.body.$[0].id}}}. It also reads {@code # @approve-device <name> <email>}: before
 * that request it confirms the device code from response {@code <name>} as that demo user, the step
 * a person does in the browser.
 */
class HttpFileTest extends ApiTest {

    private static final Pattern REFERENCE = Pattern.compile("\\{\\{(\\w+)\\.response\\.body\\.\\$((?:\\.\\w+|\\[\\d+])+)}}");
    private static final Pattern STEP = Pattern.compile("\\.(\\w+)|\\[(\\d+)]");
    private static final Pattern HEADER_REFERENCE = Pattern.compile("\\{\\{(\\w+)\\.response\\.headers\\.([\\w-]+)}}");
    private static final Pattern VARIABLE = Pattern.compile("^@(\\w+)\\s*=\\s*(.*)$");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    record Request(String title, String name, int expect, HttpMethod method, String url, Map<String, String> headers,
            String body, String[] approveDevice) {
    }

    @ParameterizedTest
    @ValueSource(strings = { "http/board-resources.http", "http/sharing.http", "http/board-composition.http",
            "http/capabilities.http", "http/a2a.http", "http/datasets.http" })
    void everyRequestInTheHttpFileReturnsItsExpectedStatus(String file) throws Exception {
        Path path = Path.of(file);
        List<Request> requests = parse(Files.readString(path));
        assertThat(requests).as("requests in %s", path).hasSizeGreaterThan(10);

        Map<String, JsonNode> responses = new HashMap<>();
        Map<String, HttpHeaders> headers = new HashMap<>();
        // The file signs itself in, so the client starts with no session and no token.
        RestTestClient anonymous = signedIn.anonymous();
        for (Request request : requests) {
            if (request.approveDevice() != null) {
                // What the person does in the browser between the two sign in requests.
                JsonNode device = responses.get(request.approveDevice()[0]);
                assertThat(device).as("an earlier request named %s", request.approveDevice()[0]).isNotNull();
                signedIn.approveDevice(device.get("user_code").asString(), request.approveDevice()[1]);
            }
            String url = resolve(request.url(), responses, headers);
            var spec = anonymous.method(request.method()).uri(URI.create(url));
            request.headers().forEach((name, value) -> spec.header(name, resolve(value, responses, headers)));
            if (!request.body().isBlank()) {
                spec.body(resolve(request.body().strip(), responses, headers));
            }
            EntityExchangeResult<String> result = spec.exchange().expectBody(String.class).returnResult();

            assertThat(result.getStatus().value())
                    .as("%s %s (%s): %s", request.method(), url, request.title(), result.getResponseBody())
                    .isEqualTo(request.expect());
            if (request.name() != null) {
                responses.put(request.name(), JSON.readTree(result.getResponseBody()));
                headers.put(request.name(), result.getResponseHeaders());
            }
        }
    }

    private static List<Request> parse(String file) {
        Map<String, String> variables = new HashMap<>();
        List<Request> requests = new ArrayList<>();
        String[] blocks = file.replace("\r\n", "\n").split("\n###");
        for (String line : blocks[0].split("\n")) {
            Matcher variable = VARIABLE.matcher(line);
            if (variable.matches()) {
                variables.put(variable.group(1), variable.group(2).trim());
            }
        }
        for (int index = 1; index < blocks.length; index++) {
            requests.add(parseRequest(blocks[index], variables));
        }
        return requests;
    }

    private static Request parseRequest(String block, Map<String, String> variables) {
        String[] lines = block.split("\n", -1);
        String title = lines[0].trim();
        String name = null;
        String[] approveDevice = null;
        int expect = -1;
        int line = 1;
        for (; line < lines.length && (lines[line].startsWith("#") || lines[line].isBlank()); line++) {
            String comment = lines[line].replaceFirst("^#\\s*", "");
            if (comment.startsWith("@name ")) {
                name = comment.substring(6).trim();
            } else if (comment.startsWith("@approve-device ")) {
                approveDevice = comment.substring(16).trim().split("\\s+");
            } else if (comment.startsWith("@expect ")) {
                expect = Integer.parseInt(comment.substring(8).trim());
            }
        }
        String[] requestLine = substitute(lines[line++], variables).split(" ", 2);
        Map<String, String> headers = new HashMap<>();
        for (; line < lines.length && !lines[line].isBlank(); line++) {
            String[] header = lines[line].split(":", 2);
            headers.put(header[0].trim(), substitute(header[1].trim(), variables));
        }
        StringBuilder body = new StringBuilder();
        for (; line < lines.length; line++) {
            body.append(lines[line]).append('\n');
        }
        assertThat(expect).as("# @expect on '%s'", title).isPositive();
        String url = requestLine[1].trim().replaceFirst("^http://localhost:\\d+", "");
        return new Request(title, name, expect, HttpMethod.valueOf(requestLine[0]), url, headers, body.toString(),
                approveDevice);
    }

    private static String substitute(String text, Map<String, String> variables) {
        String result = text;
        for (var variable : variables.entrySet()) {
            result = result.replace("{{" + variable.getKey() + "}}", variable.getValue());
        }
        return result;
    }

    /** Replaces REST Client references to earlier responses: {@code {{name.response.body.$.path}}} and
     * {@code {{name.response.headers.Name}}}. */
    private static String resolve(String text, Map<String, JsonNode> responses, Map<String, HttpHeaders> headers) {
        Matcher header = HEADER_REFERENCE.matcher(text);
        StringBuilder withHeaders = new StringBuilder();
        while (header.find()) {
            HttpHeaders named = headers.get(header.group(1));
            assertThat(named).as("an earlier request named %s", header.group(1)).isNotNull();
            assertThat(named.getFirst(header.group(2))).as("header %s of %s", header.group(2), header.group(1))
                    .isNotNull();
            header.appendReplacement(withHeaders, Matcher.quoteReplacement(named.getFirst(header.group(2))));
        }
        header.appendTail(withHeaders);
        Matcher reference = REFERENCE.matcher(withHeaders.toString());
        StringBuilder result = new StringBuilder();
        while (reference.find()) {
            JsonNode node = responses.get(reference.group(1));
            assertThat(node).as("an earlier request named %s", reference.group(1)).isNotNull();
            Matcher step = STEP.matcher(reference.group(2));
            while (step.find()) {
                node = step.group(1) != null ? node.get(step.group(1)) : node.get(Integer.parseInt(step.group(2)));
            }
            reference.appendReplacement(result, Matcher.quoteReplacement(node.asString()));
        }
        reference.appendTail(result);
        return result.toString();
    }
}
