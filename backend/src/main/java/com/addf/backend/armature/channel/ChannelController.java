package com.addf.backend.armature.channel;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.problem.ResourceNotFoundException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code /notificationPreference/me}, the caller's channels; {@code /notification}, what was sent to them (SPEC-INC-09,
 * 09c). Only one's own; nobody reads or sets another person's.
 */
@PrimaryAdapter
@RestController
@Tag(name = "Notifications", description = "Your channels, and what Armature sent you on them")
@ApiResponse(responseCode = "4XX", description = "A problem (RFC 9457)",
        content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE))
class ChannelController {

    static final String PREFERENCE = "/notificationPreference/me";

    /** What a preference request holds. */
    record PreferenceRequest(List<NotificationPreference.Entry> channels) {
    }

    private final NotificationPreferences preferences;
    private final NotificationLog log;
    private final ChannelRouter router;

    ChannelController(NotificationPreferences preferences, NotificationLog log, ChannelRouter router) {
        this.preferences = preferences;
        this.log = log;
        this.router = router;
    }

    @Operation(summary = "Read your notification preference", description = "Your channels in the order Armature tries "
            + "them; in app always comes last. Also lists every channel Armature has and what it can carry.")
    @GetMapping(path = PREFERENCE, produces = MediaType.APPLICATION_JSON_VALUE)
    Map<String, Object> preference(Actor actor) {
        return representation(preferences.of(actor));
    }

    @Operation(summary = "Set your notification preference", description = "channels: [{ channel: email | sms | teams | "
            + "slack, address, urgentOnly }], in the order to try them. Each address must suit its channel.")
    @PutMapping(path = PREFERENCE, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    Map<String, Object> setPreference(Actor actor, @RequestBody PreferenceRequest request) {
        return representation(preferences.set(actor, request.channels() == null ? List.of() : request.channels()));
    }

    @Operation(summary = "List what Armature sent you", description = "Newest first, the last 200, each with every "
            + "channel tried and what it sent.")
    @GetMapping(path = "/notification", produces = MediaType.APPLICATION_JSON_VALUE)
    List<Map<String, Object>> notifications(Actor actor) {
        return log.of(actor.userId()).stream().map(ChannelController::notification).toList();
    }

    @Operation(summary = "Read one notification")
    @GetMapping(path = "/notification/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    Map<String, Object> notification(Actor actor, @PathVariable String id) {
        return log.find(actor.userId(), id).map(ChannelController::notification)
                .orElseThrow(() -> new ResourceNotFoundException("notification", id));
    }

    private Map<String, Object> representation(NotificationPreference preference) {
        Map<String, Object> shown = new LinkedHashMap<>();
        shown.put("id", "me");
        shown.put("href", PREFERENCE);
        shown.put("@type", "NotificationPreference");
        shown.put("channels", preference.channels());
        Map<String, Object> available = new LinkedHashMap<>();
        router.channels().values().stream().sorted(java.util.Comparator.comparing(OutboundChannel::id))
                .forEach(channel -> available.put(channel.id(), channel.capabilities()));
        shown.put("availableChannels", available);
        shown.put("_links", Map.of("self", Map.of("href", PREFERENCE)));
        return shown;
    }

    private static Map<String, Object> notification(Notification notification) {
        Map<String, Object> shown = new LinkedHashMap<>();
        shown.put("id", notification.id());
        shown.put("href", "/notification/" + notification.id());
        shown.put("@type", "Notification");
        shown.put("creationDate", notification.creationDate().toString());
        shown.put("kind", notification.notice().kind());
        shown.put("subject", notification.notice().subject());
        shown.put("summary", notification.notice().summary());
        shown.put("deliveredOn", notification.deliveredOn());
        shown.put("attempts", notification.attempts());
        shown.put("_links", Map.of("self", Map.of("href", "/notification/" + notification.id()),
                "related", Map.of("href", notification.notice().link().href())));
        return shown;
    }
}
