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
 * sources push see the change (INC-04c). Since SPEC-INC-09 (09a, decision 5) the Fiber service sends a real
 * webhook instead, through its hub ({@link FiberHub}): {@code connection.degraded} when its connection goes
 * down, {@code connection.restored} when it comes back, {@code connection.changed} for any other change.
 */
@Component
public class DemoScenario {

    /** Each service's address and everything it serves, so a move can tell which ones changed. */
    private static final Map<String, Function<DemoStep, List<?>>> SERVICES = new LinkedHashMap<>();

    static {
        SERVICES.put(DemoData.FIVE_G, step -> List.of(DemoData.fiveGServices(step), DemoData.fiveGUsage(step)));
        SERVICES.put(DemoData.DEVICES, DemoData::devices);
        SERVICES.put(DemoData.BILLING, step -> List.of(DemoData.bills(step), DemoData.charges(step)));
    }

    private final ApplicationEventPublisher events;
    private final FiberHub fiberHub;
    private volatile DemoStep step = DemoStep.NORMAL;

    public DemoScenario(ApplicationEventPublisher events, FiberHub fiberHub) {
        this.events = events;
        this.fiberHub = fiberHub;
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
        fiberEvent(before, next);
    }

    /** What the Fiber service tells its hub's subscribers about a move, if its data changed at all. */
    private void fiberEvent(DemoStep before, DemoStep next) {
        List<?> was = List.of(DemoData.fiberServices(before), DemoData.fiberAlarms(before));
        List<?> now = List.of(DemoData.fiberServices(next), DemoData.fiberAlarms(next));
        if (was.equals(now)) {
            return;
        }
        String healthBefore = DemoData.fiberHealth(before);
        String healthNow = DemoData.fiberHealth(next);
        String type = healthBefore.equals(healthNow) ? FiberHub.CHANGED
                : "Down".equals(healthNow) ? FiberHub.DEGRADED : FiberHub.RESTORED;
        Map<String, Object> service = new LinkedHashMap<>();
        service.put("id", "fbr-001");
        service.put("href", DemoData.FIBER + "/service/fbr-001");
        service.put("@type", "Service");
        service.put("connectionHealth", healthNow);
        fiberHub.publish(type, Map.of("service", service));
    }
}
