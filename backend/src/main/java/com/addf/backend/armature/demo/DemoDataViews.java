package com.addf.backend.armature.demo;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.addf.backend.armature.datasource.DataView;
import com.addf.backend.armature.datasource.DataViewProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.stereotype.Component;

/**
 * One data view per demo service (SPEC-INC-05, 05a): the questions the assistant can answer from them,
 * and the queries the <em>Customer services</em> board's gadgets use. Each reads its service through
 * {@code RestSource}, shaped with {@code select} and {@code map}, and asks to be told of changes
 * ({@code updateMode} {@code push}), since the demo services announce every scenario step.
 */
@Component
@ConditionalOnBooleanProperty(name = "armature.demo.enabled", matchIfMissing = true)
class DemoDataViews implements DataViewProvider {

    static final String FIBER = "fiber-connection";
    static final String FIVE_G = "5g-usage";
    static final String DEVICES = "devices";
    static final String CHARGES = "billing-charges";

    @Override
    public List<DataView> dataViews() {
        return List.of(
                new DataView(FIBER, "Fiber connection", "whether the main office fiber connection is up or down "
                        + "now (Fiber service)", "StatisticComponent",
                        Map.of("statLabel", "Main office fiber", "statCaption", "From the fiber service"),
                        source(DemoSetup.FIBER_ENDPOINT, "/service", "/0",
                                pointers("value", "/serviceCharacteristic/0/value", "label", "/name"))),
                new DataView(FIVE_G, "5G data usage (GB)", "5G failover data used per day, in GB, including spikes "
                        + "during outages (5G service)", "LineChartComponent", Map.of(),
                        source(DemoSetup.FIVE_G_ENDPOINT, "/usage", null,
                                pointers("name", "/usageDate", "value", "/usageCharacteristic/0/value"))),
                new DataView(DEVICES, "Devices", "each router and access point with its connection, failover state, "
                        + "and firmware (Device Management)", "TableComponent",
                        Map.of("tableColumns", "name,connection,failover,firmware"),
                        source(DemoSetup.DEVICES_ENDPOINT, "/resource", null, pointers("name", "/name", "connection",
                                "/resourceCharacteristic/1/value", "failover", "/resourceCharacteristic/2/value",
                                "firmware", "/resourceCharacteristic/0/value"))),
                new DataView(CHARGES, "Charges by service (USD)", "this month's bill charges by service in USD, "
                        + "including overage and credits (Billing)", "BarChartComponent", Map.of(),
                        source(DemoSetup.BILLING_ENDPOINT, "/appliedCustomerBillingRate", null,
                                pointers("name", "/name", "value", "/taxExcludedAmount/value"))));
    }

    private static Map<String, Object> source(String endpoint, String path, String select, Map<String, String> map) {
        Map<String, Object> source = new LinkedHashMap<>();
        source.put("@type", "RestSource");
        source.put("endpoint", Map.of("id", endpoint));
        source.put("path", path);
        if (select != null) {
            source.put("select", select);
        }
        source.put("map", map);
        source.put("updateMode", "push");
        return source;
    }

    /** A {@code map} in the order written, so shaped rows keep their columns in that order. */
    private static Map<String, String> pointers(String... pairs) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put(pairs[i], pairs[i + 1]);
        }
        return map;
    }
}
