package com.addf.backend.armature.channel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.mock.env.MockEnvironment;

/**
 * What every {@link OutboundChannel} does (SPEC-INC-09, 09c): it takes a usable address, refuses a missing or unusable
 * one with a reason, fails a delivery to one rather than sending, and can be switched off.
 */
class OutboundChannelContractTest {

    private static final Rendering RENDERING = new Rendering("Subject", "text/plain", "Body", "Body");

    static Stream<Arguments> channels() {
        MockEnvironment on = new MockEnvironment();
        return Stream.of(
                Arguments.of(new Channels.Email(on), "alice@example.com", "alice at example"),
                Arguments.of(new Channels.Sms(on), "+12015550123", "201-555-0123"),
                Arguments.of(new Channels.Teams(on), "https://teams.example.invalid/webhook/a", "http://teams/hook"),
                Arguments.of(new Channels.Slack(on), "https://hooks.slack.example.invalid/T1/B2", "slack://hook"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("channels")
    void aUsableAddressIsDeliveredToAndAnyOtherIsRefused(OutboundChannel channel, String usable, String unusable) {
        assertThat(channel.addressProblem(usable)).isEmpty();
        assertThat(channel.addressProblem(unusable)).isPresent();
        assertThat(channel.addressProblem(null)).hasValueSatisfying(why -> assertThat(why).contains("no address"));
        assertThat(channel.deliver(usable, RENDERING)).isEqualTo("outbox");
        assertThatThrownBy(() -> channel.deliver(unusable, RENDERING)).isInstanceOf(DeliveryFailedException.class);
        assertThat(channel.capabilities()).isNotNull();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("channels")
    void aChannelCanBeSwitchedOff(OutboundChannel channel, String usable, String unusable) {
        MockEnvironment off = new MockEnvironment().withProperty("armature.channel." + channel.id() + ".enabled", "false");
        OutboundChannel switchedOff = switch (channel.id()) {
            case "email" -> new Channels.Email(off);
            case "sms" -> new Channels.Sms(off);
            case "teams" -> new Channels.Teams(off);
            default -> new Channels.Slack(off);
        };
        assertThatThrownBy(() -> switchedOff.deliver(usable, RENDERING)).isInstanceOf(DeliveryFailedException.class)
                .hasMessageContaining("switched off");
    }

    @org.junit.jupiter.api.Test
    void theInAppChannelAlwaysDelivers() {
        Channels.InApp inApp = new Channels.InApp();
        assertThat(inApp.addressProblem(null)).isEmpty();
        assertThat(inApp.deliver(null, RENDERING)).isEqualTo("notification list");
    }
}
