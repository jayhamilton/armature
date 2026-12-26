package com.addf.backend.armature.a2a;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.addf.backend.armature.identity.Permission;

import io.a2a.spec.AgentCapabilities;
import io.a2a.spec.AgentCard;
import io.a2a.spec.AgentInterface;
import io.a2a.spec.AgentProvider;
import io.a2a.spec.AgentSkill;
import io.a2a.spec.ClientCredentialsOAuthFlow;
import io.a2a.spec.OAuth2SecurityScheme;
import io.a2a.spec.OAuthFlows;
import io.a2a.spec.TransportProtocol;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Armature's agent card (A2A 0.3): who it is, where to send JSON-RPC, and the skills, taken from the registered
 * {@link SkillHandler}s so the card offers exactly what the executor can do. No streaming and no push
 * notifications (SPEC-INC-08, decision 6). One security scheme (08b): OAuth 2 at Armature's issuer, where a peer
 * gets a token with client credentials and exchanges the person's token for one that names both; each skill lists
 * the scopes it needs.
 */
@Component
class ArmatureAgentCard {

    static final String PROTOCOL_VERSION = "0.3.0";
    static final String SCHEME = "armature";

    /** The scopes a peer may be granted, as the card describes them: each is one of Armature's permissions. */
    private static final Map<Permission, String> SCOPES = new EnumMap<>(Map.of(
            Permission.AGENT_COMPOSE, "Propose boards for the person (compose-board)",
            Permission.BOARD_READ, "Read the person's boards (summarize-board)",
            Permission.BOARD_EDIT, "Apply proposals to the person's boards (compose-board with apply)",
            Permission.ANSWER_PIN, "Answer the person's questions with gadgets they can pin (answer-with-gadget)"));
    private static final List<String> MODES = List.of("application/json", "text/plain");

    private final AgentCard card;

    ArmatureAgentCard(ArmatureAgentExecutor executor, A2aLinks links,
            @Value("${armature.capability.engine-version:1.2.0}") String version) {
        this.card = new AgentCard.Builder()
                .name("Armature")
                .description("Composes dashboards (boards) for a person, answers questions about their services "
                        + "and bills as gadgets they can pin, and summarizes their boards. Every request is carried "
                        + "out as the person, with what Armature lets them see and do.")
                .url(links.endpoint())
                .preferredTransport(TransportProtocol.JSONRPC.asString())
                .additionalInterfaces(List.of(new AgentInterface(TransportProtocol.JSONRPC.asString(), links.endpoint())))
                .provider(new AgentProvider("Armature", links.absolute("/")))
                .version(version)
                .capabilities(new AgentCapabilities(false, false, false, List.of()))
                .defaultInputModes(MODES)
                .defaultOutputModes(MODES)
                .skills(executor.skills().stream().map(ArmatureAgentCard::withSecurity).toList())
                .securitySchemes(Map.of(SCHEME, new OAuth2SecurityScheme(new OAuthFlows(null,
                        new ClientCredentialsOAuthFlow(null, scopes(), links.absolute("/oauth2/token")), null, null),
                        "Register the peer as a client with Armature's issuer. Get a token of its own with client "
                                + "credentials, then exchange the person's access token (subject_token) for one that "
                                + "names both, with the peer's token as actor_token (OAuth 2.0 token exchange, RFC 8693, "
                                + "grant type urn:ietf:params:oauth:grant-type:token-exchange) and the scopes the "
                                + "request needs. Armature acts as the person, capped by those scopes.",
                        links.absolute("/.well-known/oauth-authorization-server"))))
                .security(List.of(Map.of(SCHEME, Arrays.stream(Permission.values()).filter(SCOPES::containsKey)
                        .map(Permission::code).toList())))
                .protocolVersion(PROTOCOL_VERSION)
                .build();
    }

    AgentCard card() {
        return card;
    }

    /** The skill as its handler describes it, with the scopes a peer needs for it. */
    private static AgentSkill withSecurity(SkillHandler handler) {
        AgentSkill skill = handler.skill();
        return new AgentSkill(skill.id(), skill.name(), skill.description(), skill.tags(), skill.examples(),
                skill.inputModes(), skill.outputModes(),
                List.of(Map.of(SCHEME, handler.scopes().stream().map(Permission::code).toList())));
    }

    private static Map<String, String> scopes() {
        Map<String, String> scopes = new LinkedHashMap<>();
        SCOPES.forEach((permission, description) -> scopes.put(permission.code(), description));
        return scopes;
    }
}
