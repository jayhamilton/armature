package com.addf.backend.armature.demo;

import java.util.List;
import java.util.Map;

import com.addf.backend.armature.channel.NotificationPreference;
import com.addf.backend.armature.channel.NotificationPreferences;
import com.addf.backend.armature.identity.ActorResolver;
import com.addf.backend.armature.identity.DemoUserReady;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * The demo customer's channels (SPEC-INC-09, 09c): Teams first, at a demo incoming webhook address that is never
 * called (channels deliver to the outbox), then email. Set once; a preference the customer changed is kept.
 */
@Component
@ConditionalOnBooleanProperty(name = "armature.demo.enabled", matchIfMissing = true)
class DemoChannels {

    static final String TEAMS = "https://teams.example.invalid/webhook/online-store";

    private final ActorResolver actors;
    private final NotificationPreferences preferences;

    DemoChannels(ActorResolver actors, NotificationPreferences preferences) {
        this.actors = actors;
        this.preferences = preferences;
    }

    @EventListener
    void demoUserReady(DemoUserReady ready) {
        if (DemoSetup.CUSTOMER.equals(ready.email())) {
            actors.resolve(ready.userId(), Map.of()).ifPresent(customer -> preferences.setIfAbsent(customer, List.of(
                    new NotificationPreference.Entry("teams", TEAMS, false),
                    new NotificationPreference.Entry("email", ready.email(), false))));
        }
    }
}
