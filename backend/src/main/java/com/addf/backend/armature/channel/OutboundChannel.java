package com.addf.backend.armature.channel;

import java.util.Optional;

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;

/**
 * Delivers a rendered notice to an address on one channel (plan, "Channels").
 *
 * <h2>Pattern</h2>
 * Adapter: each implementation stands for one messaging platform; the router sees only this port.
 *
 * <h2>Principle</h2>
 * Liskov substitution: every channel passes {@code OutboundChannelContract}.
 *
 * <h2>Why here</h2>
 * Email, SMS, Teams, and Slack differ in how they are reached, not in what Armature asks of them.
 *
 * <h2>How to extend</h2>
 * Implement it as a {@code @Component} with a renderer of the same id, and extend the contract test
 * (the {@code armature-add-channel} skill).
 *
 * <h2>See also</h2>
 * {@link ChannelRouter}, {@code docs/channels/README.md}.
 */
@DesignPattern(pattern = Pattern.ADAPTER, role = "Target", doc = "docs/patterns/adapter.md")
@SolidPrinciple(value = Principle.LISKOV_SUBSTITUTION, note = "Every channel passes OutboundChannelContract.")
public interface OutboundChannel {

    /** The channel's id, such as {@code email}; a person's preference names it. */
    String id();

    /** What the channel can carry, for its renderer and the capability matrix. */
    ChannelCapabilities capabilities();

    /** Why an address cannot be used on this channel, or empty when it can. */
    Optional<String> addressProblem(String address);

    /**
     * Delivers the rendering to the address.
     *
     * @return where it went, in a few words, such as {@code outbox} or a provider's message id
     * @throws DeliveryFailedException when it could not be delivered, so the router tries the next channel
     */
    String deliver(String address, Rendering rendering);
}
