package com.addf.backend.armature.channel;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import tools.jackson.databind.json.JsonMapper;

/**
 * The chain (SPEC-INC-09, 09c): the person's channels in their order, each passing the notice on when it cannot take
 * it, and the in app channel last.
 */
class ChannelRouterTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Notice NOTICE = ChannelRenderingTest.ANSWER_CHANGED;

    private final ChannelRouter router = router(new MockEnvironment());

    @Test
    void theFirstChannelThatTakesItEndsTheChain() {
        List<Notification.Attempt> attempts = router.route(NOTICE, preference(
                new NotificationPreference.Entry("teams", "https://teams.example.invalid/webhook/a", false),
                new NotificationPreference.Entry("email", "alice@example.com", false)));

        assertThat(attempts).extracting(Notification.Attempt::channel).containsExactly("teams");
        assertThat(attempts.getFirst().outcome()).isEqualTo(Notification.Outcome.DELIVERED);
        assertThat(attempts.getFirst().rendering().body()).contains("AdaptiveCard");
    }

    @Test
    void aChannelThatFailsOrIsSwitchedOffPassesItOn() {
        ChannelRouter teamsOff = router(new MockEnvironment().withProperty("armature.channel.teams.enabled", "false"));
        List<Notification.Attempt> attempts = teamsOff.route(NOTICE, preference(
                new NotificationPreference.Entry("teams", "https://teams.example.invalid/webhook/a", false),
                new NotificationPreference.Entry("email", "alice@example.com", false)));

        assertThat(attempts).extracting(Notification.Attempt::channel, Notification.Attempt::outcome).containsExactly(
                org.assertj.core.groups.Tuple.tuple("teams", Notification.Outcome.FAILED),
                org.assertj.core.groups.Tuple.tuple("email", Notification.Outcome.DELIVERED));
    }

    @Test
    void anUrgentOnlyChannelPassesANormalNoticeAndInAppEndsEveryChain() {
        List<Notification.Attempt> attempts = router.route(NOTICE, preference(
                new NotificationPreference.Entry("sms", "+12015550123", true)));

        assertThat(attempts).extracting(Notification.Attempt::channel, Notification.Attempt::outcome).containsExactly(
                org.assertj.core.groups.Tuple.tuple("sms", Notification.Outcome.SKIPPED),
                org.assertj.core.groups.Tuple.tuple("inApp", Notification.Outcome.DELIVERED));

        Notice urgent = new Notice(NOTICE.kind(), Notice.Urgency.URGENT, NOTICE.subject(), NOTICE.summary(),
                NOTICE.items(), NOTICE.link());
        assertThat(router.route(urgent, preference(new NotificationPreference.Entry("sms", "+12015550123", true))))
                .extracting(Notification.Attempt::channel).containsExactly("sms");
    }

    @Test
    void noPreferenceMeansInAppOnly() {
        assertThat(router.route(NOTICE, NotificationPreference.none("alice", "org")))
                .extracting(Notification.Attempt::channel).containsExactly("inApp");
    }

    private static NotificationPreference preference(NotificationPreference.Entry... entries) {
        return new NotificationPreference("alice", "org", List.of(entries));
    }

    private static ChannelRouter router(MockEnvironment environment) {
        return new ChannelRouter(List.of(new Channels.Email(environment), new Channels.Sms(environment),
                new Channels.Teams(environment), new Channels.Slack(environment), new Channels.InApp()),
                List.of(new Renderers.Email(), new Renderers.Sms(), new Renderers.Teams(JSON), new Renderers.Slack(JSON),
                        new Renderers.InApp()));
    }
}
