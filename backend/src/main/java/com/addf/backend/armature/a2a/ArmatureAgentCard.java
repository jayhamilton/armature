package com.addf.backend.armature.a2a;

import java.util.List;

import io.a2a.spec.AgentCapabilities;
import io.a2a.spec.AgentCard;
import io.a2a.spec.AgentInterface;
import io.a2a.spec.AgentProvider;
import io.a2a.spec.TransportProtocol;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Armature's agent card (A2A 0.3): who it is, where to send JSON-RPC, and the skills, taken from the registered
 * {@link SkillHandler}s so the card offers exactly what the executor can do. No streaming and no push
 * notifications (SPEC-INC-08, decision 6).
 */
@Component
class ArmatureAgentCard {

    static final String PROTOCOL_VERSION = "0.3.0";
    private static final List<String> MODES = List.of("application/json", "text/plain");

    private final AgentCard card;

    ArmatureAgentCard(ArmatureAgentExecutor executor, A2aLinks links,
            @Value("${armature.capability.engine-version:1.1.0}") String version) {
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
                .skills(executor.skills().stream().map(SkillHandler::skill).toList())
                .protocolVersion(PROTOCOL_VERSION)
                .build();
    }

    AgentCard card() {
        return card;
    }
}
