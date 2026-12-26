package com.addf.backend.armature.channel;

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;

/**
 * Turns a {@link Notice} into one channel's format (plan, "Channels"): email HTML and text, SMS text, a Teams Adaptive
 * Card, Slack Block Kit.
 *
 * <h2>Pattern</h2>
 * Strategy with registry: the router finds the renderer by channel id.
 *
 * <h2>Principle</h2>
 * Interface segregation: rendering is apart from delivery ({@link OutboundChannel}), so a format is tested by golden
 * files without sending anything, and a channel can be connected without touching its format.
 *
 * <h2>Why here</h2>
 * Each channel has its own format and limits, and the notice must not know which one it is going to.
 *
 * <h2>How to extend</h2>
 * Add a {@code @Component} with the new channel's id, and its golden files (the {@code armature-add-channel} skill).
 *
 * <h2>See also</h2>
 * {@code docs/channels/README.md}.
 */
@DesignPattern(pattern = Pattern.STRATEGY_REGISTRY, role = "Strategy", doc = "docs/patterns/strategy-registry.md")
@SolidPrinciple(value = Principle.INTERFACE_SEGREGATION, note = "Rendering is apart from delivery.")
public interface ChannelRenderer {

    /** The channel it renders for, such as {@code teams}. */
    String channel();

    Rendering render(Notice notice);
}
