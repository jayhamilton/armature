package com.addf.backend.armature.a2aclient;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import com.addf.backend.armature.datasource.DataSourceUnavailableException;
import com.addf.backend.armature.datasource.EndpointClient;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import io.a2a.spec.AgentCard;
import io.a2a.spec.AgentSkill;
import io.a2a.spec.Artifact;
import io.a2a.spec.DataPart;
import io.a2a.spec.EventKind;
import io.a2a.spec.JSONRPCError;
import io.a2a.spec.Message;
import io.a2a.spec.MessageSendParams;
import io.a2a.spec.Part;
import io.a2a.spec.SendMessageRequest;
import io.a2a.spec.SendMessageResponse;
import io.a2a.spec.Task;
import io.a2a.spec.TextPart;
import io.a2a.util.Utils;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Armature's calls to peer agents (SPEC-INC-08, 08d): read an agent card, and send {@code message/send} with a
 * skill's input as a data part. The card's address passes {@link EndpointClient#allowed} first, and the JSON-RPC
 * address the card names must be on the card's own origin or pass the allow list too; redirects are not followed.
 * Requests carry no credentials (a peer that needs them is a later increment, as for MCP servers).
 *
 * <h2>Pattern</h2>
 * Adapter: it adapts the A2A SDK's spec types to records of Armature's own ({@link PeerAgentCard},
 * {@link PeerReply}), so the SDK stays inside this module and the {@code a2a} module.
 *
 * <h2>Principle</h2>
 * One implementation, so no port (ADR-0010's rule); callers use this class, and the records keep them free of the
 * SDK.
 *
 * <h2>Why here</h2>
 * The activation check and the data source both talk to the same peers; one place keeps one way of reaching them and
 * of turning a failure into {@code data-source-unavailable}.
 *
 * <h2>How to extend</h2>
 * Add a method per A2A request a caller needs, answering a record of this module. Credentials toward a peer belong
 * here when they arrive, beside the allow list.
 *
 * <h2>See also</h2>
 * {@code McpConnections}, the same role for MCP servers; {@code A2aSkillSource}.
 */
@Component
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
public class A2aPeers {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(15);

    private final EndpointClient addresses;
    private final JsonMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER).build();

    public A2aPeers(EndpointClient addresses, JsonMapper json) {
        this.addresses = addresses;
        this.json = json;
    }

    /** The peer's card; also proves it answers. */
    public PeerAgentCard card(String cardAddress) {
        AgentCard card = agentCard(cardAddress);
        return new PeerAgentCard(card.name(), card.description(), card.version(), card.url(),
                card.skills() == null ? List.of() : card.skills().stream().map(AgentSkill::id).toList());
    }

    /**
     * Asks the peer for {@code skill} with {@code input} as the message's data part (and {@code skill} in its metadata),
     * and waits for its answer.
     */
    public PeerReply send(String cardAddress, String skill, Map<String, Object> input) {
        AgentCard card = agentCard(cardAddress);
        URI endpoint = endpoint(cardAddress, card);
        Message message = new Message.Builder().role(Message.Role.USER).messageId(UUID.randomUUID().toString())
                .parts(new DataPart(input)).metadata(Map.of("skill", skill)).build();
        SendMessageRequest request = new SendMessageRequest(UUID.randomUUID().toString(),
                new MessageSendParams.Builder().message(message).build());
        String body;
        try {
            body = post(endpoint, Utils.OBJECT_MAPPER.writeValueAsString(request));
        } catch (IOException unwritable) {
            throw unavailable(cardAddress, unwritable.getMessage());
        }
        SendMessageResponse response;
        try {
            response = Utils.OBJECT_MAPPER.readValue(body, SendMessageResponse.class);
        } catch (IOException unreadable) {
            throw unavailable(cardAddress, "it answered something that is not an A2A response");
        }
        JSONRPCError error = response.getError();
        if (error != null) {
            throw unavailable(cardAddress, "it answered the error '" + error.getMessage() + "'");
        }
        return reply(response.getResult());
    }

    private AgentCard agentCard(String cardAddress) {
        URI uri = addresses.allowed(cardAddress);
        String body = get(cardAddress, uri);
        try {
            return Utils.OBJECT_MAPPER.readValue(body, AgentCard.class);
        } catch (IOException | RuntimeException unreadable) {
            throw unavailable(cardAddress, "its answer is not an agent card");
        }
    }

    /** The card's JSON-RPC address: on the card's own origin, or itself an address Armature may reach. */
    private URI endpoint(String cardAddress, AgentCard card) {
        URI cardUri = addresses.allowed(cardAddress);
        URI url;
        try {
            url = URI.create(card.url());
        } catch (IllegalArgumentException | NullPointerException notAnAddress) {
            throw unavailable(cardAddress, "its card names no JSON-RPC address");
        }
        boolean sameOrigin = Objects.equals(url.getScheme(), cardUri.getScheme())
                && Objects.equals(url.getHost(), cardUri.getHost()) && url.getPort() == cardUri.getPort();
        return sameOrigin ? url : addresses.allowed(card.url());
    }

    private PeerReply reply(EventKind result) {
        if (result instanceof Task task) {
            JsonNode data = null;
            for (Artifact artifact : task.getArtifacts() == null ? List.<Artifact>of() : task.getArtifacts()) {
                data = data != null ? data : firstData(artifact.parts());
            }
            Message status = task.getStatus().message();
            return new PeerReply(task.getStatus().state().asString(),
                    data != null ? data : status == null ? null : firstData(status.getParts()),
                    status == null ? null : text(status.getParts()));
        }
        Message message = (Message) result;
        return new PeerReply("completed", firstData(message.getParts()), text(message.getParts()));
    }

    private JsonNode firstData(List<Part<?>> parts) {
        return parts == null ? null : parts.stream().filter(DataPart.class::isInstance).map(DataPart.class::cast)
                .findFirst().map(part -> json.valueToTree(part.getData())).map(JsonNode.class::cast).orElse(null);
    }

    private static String text(List<Part<?>> parts) {
        return parts == null ? null : parts.stream().filter(TextPart.class::isInstance).map(TextPart.class::cast)
                .map(TextPart::getText).findFirst().orElse(null);
    }

    private String get(String cardAddress, URI uri) {
        return exchange(cardAddress, HttpRequest.newBuilder(uri).timeout(REQUEST_TIMEOUT)
                .header("Accept", "application/json").GET().build());
    }

    private String post(URI uri, String body) {
        return exchange(uri.toString(), HttpRequest.newBuilder(uri).timeout(REQUEST_TIMEOUT)
                .header("Content-Type", "application/json").header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build());
    }

    private String exchange(String address, HttpRequest request) {
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) {
                throw unavailable(address, "it answered HTTP " + response.statusCode());
            }
            return response.body();
        } catch (IOException failed) {
            throw unavailable(address, failed.getMessage() == null ? failed.getClass().getSimpleName() : failed.getMessage());
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw unavailable(address, "the request was interrupted");
        }
    }

    private static DataSourceUnavailableException unavailable(String address, String why) {
        return new DataSourceUnavailableException("The peer agent at '" + address + "' did not answer as expected: "
                + why + ".");
    }
}
