package com.addf.backend.armature.demo;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The four demo services' data at each step of the scenario, shaped like the TMF Open APIs they stand
 * in for: TMF638 Service Inventory and TMF642 Alarm (Fiber), TMF638 and TMF635 Usage (5G), TMF639
 * Resource Inventory (Device Management), TMF678 Customer Bill (Billing). Only the members the demo
 * needs are filled in; every item has {@code id}, {@code href}, and {@code @type}.
 */
final class DemoData {

    static final String FIBER = "/demo/fiber";
    static final String FIVE_G = "/demo/5g";
    static final String DEVICES = "/demo/devices";
    static final String BILLING = "/demo/billing";

    private DemoData() {
    }

    // Fiber -------------------------------------------------------------------------------------------

    static List<Map<String, Object>> fiberServices(DemoStep step) {
        boolean down = step == DemoStep.OUTAGE;
        return List.of(item(FIBER + "/service", "fbr-001", "Service",
                "name", "Fiber 1 Gbps, main office",
                "state", down ? "inactive" : "active",
                "serviceCharacteristic", List.of(
                        characteristic("connectionHealth", fiberHealth(step)),
                        characteristic("latencyMs", down ? null : 4),
                        characteristic("availabilityPercent", step.reached(DemoStep.OUTAGE) ? 99.1 : 100.0))));
    }

    /** The fiber connection's health at a step: {@code Good} or {@code Down}. */
    static String fiberHealth(DemoStep step) {
        return step == DemoStep.OUTAGE ? "Down" : "Good";
    }

    static List<Map<String, Object>> fiberAlarms(DemoStep step) {
        if (!step.reached(DemoStep.OUTAGE)) {
            return List.of();
        }
        boolean cleared = step.reached(DemoStep.RESTORED);
        Map<String, Object> alarm = item(FIBER + "/alarm", "alm-7781", "Alarm",
                "alarmType", "communicationsAlarm",
                "perceivedSeverity", cleared ? "cleared" : "critical",
                "probableCause", "lossOfSignal",
                "specificProblem", "Fiber cut near the main office",
                "state", cleared ? "cleared" : "raised",
                "alarmRaisedTime", "2026-12-08T09:12:00Z",
                "affectedService", List.of(Map.of("id", "fbr-001", "href", FIBER + "/service/fbr-001")));
        if (cleared) {
            alarm.put("alarmClearedTime", "2026-12-09T16:40:00Z");
        }
        return List.of(alarm);
    }

    // 5G ----------------------------------------------------------------------------------------------

    static List<Map<String, Object>> fiveGServices(DemoStep step) {
        return List.of(item(FIVE_G + "/service", "5g-0042", "Service",
                "name", "5G failover line",
                "state", "active",
                "serviceCharacteristic", List.of(characteristic("inUse", step == DemoStep.OUTAGE),
                        characteristic("signalBars", 4), characteristic("monthlyAllowanceGB", 10))));
    }

    /** One TMF635 usage record a day; the outage days carry the routers' traffic. */
    static List<Map<String, Object>> fiveGUsage(DemoStep step) {
        List<Map<String, Object>> usage = new ArrayList<>();
        double[] normal = { 0.3, 0.2, 0.4, 0.3, 0.5, 0.2, 0.3 };
        for (int day = 1; day <= 7; day++) {
            usage.add(usage(day, normal[day - 1]));
        }
        if (step.reached(DemoStep.OUTAGE)) {
            usage.add(usage(8, 18.4));
            usage.add(usage(9, 21.7));
        }
        if (step.reached(DemoStep.RESTORED)) {
            usage.add(usage(10, 0.4));
        }
        return usage;
    }

    private static Map<String, Object> usage(int day, double gigabytes) {
        String date = String.format("2026-12-%02d", day);
        return item(FIVE_G + "/usage", "use-" + date, "Usage",
                "usageDate", date,
                "usageType", "data",
                "status", "rated",
                "usageCharacteristic", List.of(characteristic("dataGB", gigabytes)));
    }

    // Device Management -------------------------------------------------------------------------------

    static List<Map<String, Object>> devices(DemoStep step) {
        boolean failedOver = step == DemoStep.OUTAGE;
        return List.of(
                router("rtr-01", "Main office router", failedOver, "7.2.1"),
                router("rtr-02", "Warehouse router", failedOver, "7.1.9"),
                item(DEVICES + "/resource", "ap-01", "LogicalResource",
                        "name", "Lobby access point",
                        "resourceStatus", "available",
                        "operationalState", "enable",
                        "resourceCharacteristic", List.of(characteristic("firmware", "3.4.0"),
                                characteristic("connection", "LAN"), characteristic("failover", "Not used"))));
    }

    private static Map<String, Object> router(String id, String name, boolean failedOver, String firmware) {
        return item(DEVICES + "/resource", id, "PhysicalResource",
                "name", name,
                "resourceStatus", "available",
                "operationalState", "enable",
                "resourceCharacteristic", List.of(characteristic("firmware", firmware),
                        characteristic("connection", failedOver ? "5G" : "Fiber"),
                        characteristic("failover", failedOver ? "Active" : "Standby")));
    }

    // Billing -----------------------------------------------------------------------------------------

    static List<Map<String, Object>> bills(DemoStep step) {
        double total = charges(step).stream()
                .mapToDouble(charge -> ((Number) amount(charge).get("value")).doubleValue()).sum();
        return List.of(item(BILLING + "/customerBill", "bill-2026-12", "CustomerBill",
                "billNo", "2026-12",
                "state", step.reached(DemoStep.BILLED) ? "new" : "inProgress",
                "billingPeriod", Map.of("startDateTime", "2026-12-01T00:00:00Z", "endDateTime", "2026-12-31T23:59:59Z"),
                "taxExcludedAmount", money(Math.round(total * 100) / 100.0)));
    }

    /** TMF678 applied customer billing rates: one per service, plus the overage and the credit. */
    static List<Map<String, Object>> charges(DemoStep step) {
        List<Map<String, Object>> charges = new ArrayList<>();
        charges.add(charge("chg-fiber", "Fiber", "recurring", 120.00));
        charges.add(charge("chg-5g", "5G", "recurring", 35.00));
        charges.add(charge("chg-devices", "Device Management", "recurring", 15.00));
        if (step.reached(DemoStep.BILLED)) {
            charges.add(charge("chg-5g-overage", "5G data overage", "usage", 84.50));
        }
        if (step.reached(DemoStep.CREDITED)) {
            charges.add(charge("chg-outage-credit", "Outage credit", "credit", -84.50));
        }
        return charges;
    }

    private static Map<String, Object> charge(String id, String name, String type, double amount) {
        return item(BILLING + "/appliedCustomerBillingRate", id, "AppliedCustomerBillingRate",
                "name", name, "type", type, "bill", Map.of("id", "bill-2026-12", "href", BILLING + "/customerBill/bill-2026-12"),
                "taxExcludedAmount", money(amount));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> amount(Map<String, Object> charge) {
        return (Map<String, Object>) charge.get("taxExcludedAmount");
    }

    // Shared ------------------------------------------------------------------------------------------

    private static Map<String, Object> money(double value) {
        return Map.of("unit", "USD", "value", value);
    }

    private static Map<String, Object> characteristic(String name, Object value) {
        Map<String, Object> characteristic = new LinkedHashMap<>();
        characteristic.put("name", name);
        characteristic.put("value", value);
        return characteristic;
    }

    /** An item with {@code id}, {@code href}, {@code @type}, then the given members in order. */
    private static Map<String, Object> item(String collection, String id, String type, Object... members) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", id);
        item.put("href", collection + "/" + id);
        item.put("@type", type);
        for (int i = 0; i < members.length; i += 2) {
            item.put((String) members[i], members[i + 1]);
        }
        return item;
    }
}
