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
 * {@link ExternalDataChanged} for each service whose data changed, as a real system would send a
 * webhook, so gadgets whose sources push see the change (INC-04c).
 */
@Component
public class DemoScenario {

    /** Each service's address and everything it serves, so a move can tell which ones changed. */
    private static final Map<String, Function<DemoStep, List<?>>> SERVICES = new LinkedHashMap<>();

    static {
        SERVICES.put(DemoData.FIBER, step -> List.of(DemoData.fiberServices(step), DemoData.fiberAlarms(step)));
        SERVICES.put(DemoData.FIVE_G, step -> List.of(DemoData.fiveGServices(step), DemoData.fiveGUsage(step)));
        SERVICES.put(DemoData.DEVICES, DemoData::devices);
        SERVICES.put(DemoData.BILLING, step -> List.of(DemoData.bills(step), DemoData.charges(step)));
    }

    private final ApplicationEventPublisher events;
    private volatile DemoStep step = DemoStep.NORMAL;

    public DemoScenario(ApplicationEventPublisher events) {
        this.events = events;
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
    }
}
