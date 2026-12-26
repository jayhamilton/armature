/**
 * Channels (SPEC-INC-09, 09c and 09d): every way a person is reached outside Armature's own hosts. A {@link
 * com.addf.backend.armature.channel.Notice} is rendered for a channel by its {@link
 * com.addf.backend.armature.channel.ChannelRenderer} and delivered by its {@link
 * com.addf.backend.armature.channel.OutboundChannel}; the {@link com.addf.backend.armature.channel.ChannelRouter}
 * picks channels from the person's preferences and the notice's urgency, falling through when one fails. Email, SMS,
 * Teams, and Slack deliver to the outbox until a real account is connected (decision 9); the in app channel ends
 * every chain. {@code channel.internal} holds the storage adapters.
 */
@ApplicationModule(displayName = "Channel", allowedDependencies = { "answer", "board", "datasource", "identity",
        "patterns", "problem", "tmf" })
package com.addf.backend.armature.channel;

import org.springframework.modulith.ApplicationModule;
