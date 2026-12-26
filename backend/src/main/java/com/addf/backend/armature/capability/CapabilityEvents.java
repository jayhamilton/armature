package com.addf.backend.armature.capability;

import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.addf.backend.armature.datasource.ExternalDataChanged;
import com.addf.backend.armature.problem.FieldProblem;
import com.addf.backend.armature.problem.InvalidRequestException;
import com.addf.backend.armature.problem.ProblemException;
import com.addf.backend.armature.problem.ProblemType;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Takes in an event a capability's service sent to Armature's listener (SPEC-INC-09, 09a). In this order, so a
 * caller learns nothing about a capability it cannot sign for:
 *
 * <ol>
 * <li>the call is signed by the capability's hub ({@link CapabilityWebhooks#verifies}), else
 * {@code webhook-signature-invalid};</li>
 * <li>the body is a TMF event ({@code eventId}, {@code eventType}, {@code event}), the type is one the manifest
 * declares, and {@code event} fits the declared schema, else {@code invalid-request};</li>
 * <li>an {@code eventId} seen before from this capability is accepted and ignored, so a hub that retries does no
 * harm;</li>
 * <li>{@link CapabilityEventReceived} is published, and one {@link ExternalDataChanged} per endpoint the event
 * affects, so gadgets and pinned answers over that data are marked stale and refreshed, as for any pushed
 * change.</li>
 * </ol>
 *
 * <p>Nothing in the event is trusted beyond "the service says this happened": refreshes read the service again,
 * as the person who pinned or opened the gadget (decision 4).
 */
@Service
public class CapabilityEvents {

    /** How many event ids are remembered per capability to ignore repeated deliveries. */
    static final int REMEMBERED = 1_000;

    private final CapabilityRegistry registry;
    private final CapabilityWebhooks webhooks;
    private final EventSchemas schemas;
    private final ApplicationEventPublisher events;
    private final JsonMapper json;
    private final Clock clock = Clock.systemUTC();
    private final Map<String, Set<String>> seen = new ConcurrentHashMap<>();

    public CapabilityEvents(CapabilityRegistry registry, CapabilityWebhooks webhooks, EventSchemas schemas,
            ApplicationEventPublisher events, JsonMapper json) {
        this.registry = registry;
        this.webhooks = webhooks;
        this.schemas = schemas;
        this.events = events;
        this.json = json;
    }

    /**
     * @param body the request body exactly as received, since the signature covers its bytes
     * @return the event published, or empty when it was a repeat
     */
    public Optional<CapabilityEventReceived> receive(String capabilityId, String id, String timestamp,
            String signature, String body) {
        if (!webhooks.verifies(capabilityId, id, timestamp, signature, body)) {
            throw new ProblemException(ProblemType.WEBHOOK_SIGNATURE_INVALID, "The call to the listener of '"
                    + capabilityId + "' does not carry a valid signature from that capability's hub, or its timestamp "
                    + "is more than five minutes from now. Nothing was done.");
        }
        Capability capability = registry.capability(capabilityId);
        JsonNode event = parse(body);
        String type = text(event, "eventType");
        String eventId = text(event, "eventId");
        List<FieldProblem> problems = new ArrayList<>();
        if (eventId == null) {
            problems.add(new FieldProblem("/eventId", "is required."));
        }
        CapabilityManifest.Event declared = type == null ? null
                : capability.manifest().contributes().event(type).orElse(null);
        if (declared == null) {
            problems.add(new FieldProblem("/eventType", "must be an event type the capability '" + capabilityId
                    + "' declares: " + capability.manifest().contributes().events().stream()
                            .map(CapabilityManifest.Event::type).toList() + "."));
        }
        JsonNode payload = event.get("event");
        if (payload == null || !payload.isObject()) {
            problems.add(new FieldProblem("/event", "is required, the object the event is about."));
        } else if (declared != null) {
            schemas.problems(capability, declared, payload).forEach(line ->
                    problems.add(new FieldProblem("/event", line)));
        }
        if (!problems.isEmpty()) {
            throw new InvalidRequestException(problems);
        }
        if (!remember(capabilityId, eventId)) {
            return Optional.empty();
        }
        List<String> affects = declared.affects().stream()
                .map(endpoint -> capability.manifest().contributes().endpoint(endpoint))
                .flatMap(Optional::stream).map(CapabilityManifest.Endpoint::address).toList();
        CapabilityEventReceived received = new CapabilityEventReceived(UUID.randomUUID(), clock.instant(),
                capabilityId, type, eventId, eventTime(event), affects);
        events.publishEvent(received);
        affects.forEach(address -> events.publishEvent(new ExternalDataChanged(address)));
        return Optional.of(received);
    }

    private JsonNode parse(String body) {
        try {
            JsonNode event = json.readTree(body);
            if (event != null && event.isObject()) {
                return event;
            }
        } catch (JacksonException notJson) {
            // Answered below.
        }
        throw new InvalidRequestException(List.of(new FieldProblem("", "must be a JSON object, a TMF event.")));
    }

    private boolean remember(String capabilityId, String eventId) {
        Set<String> ids = seen.computeIfAbsent(capabilityId, id -> Collections.synchronizedSet(
                Collections.newSetFromMap(new LinkedHashMap<>(16, 0.75f, false) {
                    @Override
                    protected boolean removeEldestEntry(Map.Entry<String, Boolean> eldest) {
                        return size() > REMEMBERED;
                    }
                })));
        return ids.add(eventId);
    }

    private Instant eventTime(JsonNode event) {
        String time = text(event, "eventTime");
        if (time != null) {
            try {
                return Instant.parse(time);
            } catch (DateTimeParseException notATime) {
                // The service's clock is its own business; the time it arrived stands in.
            }
        }
        return clock.instant();
    }

    private static String text(JsonNode node, String member) {
        JsonNode value = node.get(member);
        return value != null && value.isString() && !value.asString().isBlank() ? value.asString() : null;
    }
}
