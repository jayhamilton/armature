package com.addf.backend.armature.demo;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import com.addf.backend.armature.datasource.ExternalDataChanged;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * The demo scenario's current step, shared by the four services. Moving it publishes
 * {@link ExternalDataChanged} for each service whose data changed, standing in for a webhook, so gadgets whose
 * sources push see the change (INC-04c). Since SPEC-INC-09 (09a, decision 5) the Hosting service sends a real
 * webhook instead, through its hub ({@link HostingHub}): {@code site.slowed} when the site slows down,
 * {@code site.recovered} when it is fast again, {@code site.changed} for any other change.
 */
@Component
public class DemoScenario {

    /** Each service's address and everything it serves, so a move can tell which ones changed. */
    private static final Map<String, Function<DemoStep, List<?>>> SERVICES = new LinkedHashMap<>();

    static {
        SERVICES.put(DemoData.TRAFFIC, step -> List.of(DemoData.trafficSites(step), DemoData.visitors(step)));
        SERVICES.put(DemoData.SERVERS, DemoData::servers);
        SERVICES.put(DemoData.BILLING, step -> List.of(DemoData.bills(step), DemoData.charges(step)));
    }

    private final ApplicationEventPublisher events;
    private final HostingHub hostingHub;
    private volatile DemoStep step = DemoStep.NORMAL;

    public DemoScenario(ApplicationEventPublisher events, HostingHub hostingHub) {
        this.events = events;
        this.hostingHub = hostingHub;
    }

    public DemoStep step() {
        return step;
    }

    /** Moves to {@code next} and reports each service whose data is now different. */
    public synchronized void move(DemoStep next) {
        DemoStep before = step;
        step = next;
        SERVICES.forEach((address, data) -> {
            if (!data.apply(before).equals(data.apply(next))) {
                events.publishEvent(new ExternalDataChanged(address));
            }
        });
        hostingEvent(before, next);
    }

    /** What the Hosting service tells its hub's subscribers about a move, if its data changed at all. */
    private void hostingEvent(DemoStep before, DemoStep next) {
        List<?> was = List.of(DemoData.sites(before), DemoData.incidents(before));
        List<?> now = List.of(DemoData.sites(next), DemoData.incidents(next));
        if (was.equals(now)) {
            return;
        }
        String healthBefore = DemoData.siteHealth(before);
        String healthNow = DemoData.siteHealth(next);
        String type = healthBefore.equals(healthNow) ? HostingHub.CHANGED
                : "Slow".equals(healthNow) ? HostingHub.SLOWED : HostingHub.RECOVERED;
        Map<String, Object> site = new LinkedHashMap<>();
        site.put("id", "site-001");
        site.put("href", DemoData.HOSTING + "/site/site-001");
        site.put("@type", "Site");
        site.put("health", healthNow);
        hostingHub.publish(type, Map.of("site", site));
    }
}
