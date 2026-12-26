package com.addf.backend.armature.channel;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import com.addf.backend.armature.patterns.Principle;
import com.addf.backend.armature.patterns.SolidPrinciple;
import org.springframework.stereotype.Component;

/**
 * Picks channels for a notice and delivers it (plan, "Routing is a strategy"; SPEC-INC-09, 09c).
 *
 * <h2>Pattern</h2>
 * Chain of Responsibility: the person's channels, in their order, then the in app channel. Each link either delivers
 * the notice, which ends the chain, or passes it on: an entry for urgent notices only passes a normal one, a channel
 * with no usable address or switched off passes, and a delivery that fails passes.
 *
 * <h2>Principle</h2>
 * Single responsibility: the router decides where, renderers decide how it looks, channels deliver.
 *
 * <h2>Why here</h2>
 * A failed delivery must not lose the notice, and the order is the person's choice, not Armature's.
 *
 * <h2>How to extend</h2>
 * A new channel joins the chain by being named in a preference; nothing here changes.
 *
 * <h2>See also</h2>
 * {@link OutboundChannel}, {@link ChannelRenderer}, {@code docs/channels/README.md}.
 */
@Component
@DesignPattern(pattern = Pattern.CHAIN_OF_RESPONSIBILITY, role = "Client", doc = "docs/patterns/chain-of-responsibility.md")
@SolidPrinciple(value = Principle.SINGLE_RESPONSIBILITY, note = "Routing apart from rendering and delivery.")
public class ChannelRouter {

    private final Map<String, OutboundChannel> channels;
    private final Map<String, ChannelRenderer> renderers;

    public ChannelRouter(List<OutboundChannel> channels, List<ChannelRenderer> renderers) {
        this.channels = channels.stream().collect(Collectors.toUnmodifiableMap(OutboundChannel::id, Function.identity()));
        this.renderers = renderers.stream().collect(Collectors.toUnmodifiableMap(ChannelRenderer::channel,
                Function.identity()));
    }

    /** Every channel Armature has, by id. */
    public Map<String, OutboundChannel> channels() {
        return channels;
    }

    /** The renderer for a channel, if it has one. */
    public Optional<ChannelRenderer> renderer(String channel) {
        return Optional.ofNullable(renderers.get(channel));
    }

    /**
     * Delivers the notice on the first channel of the chain that takes it.
     *
     * @return every link tried, in order; the last is the one that delivered
     */
    public List<Notification.Attempt> route(Notice notice, NotificationPreference preference) {
        List<Notification.Attempt> attempts = new ArrayList<>();
        List<NotificationPreference.Entry> chain = new ArrayList<>(preference.channels());
        chain.add(new NotificationPreference.Entry(Channels.InApp.ID, null, false));
        for (NotificationPreference.Entry entry : chain) {
            if (entry.urgentOnly() && notice.urgency() != Notice.Urgency.URGENT) {
                attempts.add(new Notification.Attempt(entry.channel(), entry.address(), Notification.Outcome.SKIPPED,
                        "for urgent notices only.", null));
                continue;
            }
            Notification.Attempt attempt = deliver(notice, entry.channel(), entry.address());
            attempts.add(attempt);
            if (attempt.outcome() == Notification.Outcome.DELIVERED) {
                break;
            }
        }
        return attempts;
    }

    /** Delivers the notice on one channel, without falling through: a digest goes to each channel it names. */
    public Notification.Attempt deliver(Notice notice, String channelId, String address) {
        OutboundChannel channel = channels.get(channelId);
        ChannelRenderer renderer = renderers.get(channelId);
        if (channel == null || renderer == null) {
            return new Notification.Attempt(channelId, address, Notification.Outcome.SKIPPED,
                    "Armature has no channel '" + channelId + "'.", null);
        }
        Rendering rendering = renderer.render(notice);
        try {
            String where = channel.deliver(address, rendering);
            return new Notification.Attempt(channelId, address, Notification.Outcome.DELIVERED, where, rendering);
        } catch (DeliveryFailedException failed) {
            return new Notification.Attempt(channelId, address, Notification.Outcome.FAILED, failed.getMessage(), rendering);
        } catch (RuntimeException broken) {
            return new Notification.Attempt(channelId, address, Notification.Outcome.FAILED,
                    "the channel failed (" + broken.getClass().getSimpleName() + ").", rendering);
        }
    }
}
