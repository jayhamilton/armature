package com.addf.backend.armature.channel;

import java.util.Optional;
import java.util.function.Predicate;

import org.springframework.core.env.Environment;

/**
 * A channel that does everything up to the send and then stops (SPEC-INC-09, decision 9): it checks the address, its
 * renderer has shaped the message to its limits, and the router records the rendering on the notification, which is
 * the outbox people and tests read. Connecting the channel to a real account replaces {@link #deliver} with the
 * provider's call (an SMTP send, an SMS API, a Teams or Slack incoming webhook), and nothing else changes.
 *
 * <p>{@code armature.channel.<id>.enabled=false} switches a channel off; the router then passes over it.
 */
abstract class OutboxChannel implements OutboundChannel {

    private final String id;
    private final ChannelCapabilities capabilities;
    private final Predicate<String> addressFits;
    private final String addressExample;
    private final Environment environment;

    OutboxChannel(String id, ChannelCapabilities capabilities, Predicate<String> addressFits, String addressExample,
            Environment environment) {
        this.id = id;
        this.capabilities = capabilities;
        this.addressFits = addressFits;
        this.addressExample = addressExample;
        this.environment = environment;
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public ChannelCapabilities capabilities() {
        return capabilities;
    }

    @Override
    public Optional<String> addressProblem(String address) {
        if (address == null || address.isBlank()) {
            return Optional.of("no address is set for " + id + ".");
        }
        return addressFits.test(address) ? Optional.empty()
                : Optional.of("'" + address + "' is not " + addressExample + ".");
    }

    @Override
    public String deliver(String address, Rendering rendering) {
        if (!environment.getProperty("armature.channel." + id + ".enabled", Boolean.class, true)) {
            throw new DeliveryFailedException(id + " is switched off here (armature.channel." + id + ".enabled).");
        }
        addressProblem(address).ifPresent(problem -> {
            throw new DeliveryFailedException(problem);
        });
        return "outbox";
    }
}
