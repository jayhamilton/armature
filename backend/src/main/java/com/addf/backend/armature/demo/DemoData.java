package com.addf.backend.armature.demo;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The online store's four demo services' data at each step of the scenario: an online store's site and its incidents (Hosting), its
 * visitors by day (Traffic), its servers and their automatic scaling (Servers), and its bill (Billing). Plain REST
 * resources; every item has {@code id}, {@code href}, and {@code @type}.
 */
final class DemoData {

    static final String HOSTING = "/demo/hosting";
    static final String TRAFFIC = "/demo/traffic";
    static final String SERVERS = "/demo/servers";
    static final String BILLING = "/demo/billing";

    private DemoData() {
    }

    // Hosting -----------------------------------------------------------------------------------------

    static List<Map<String, Object>> sites(DemoStep step) {
        boolean slow = step == DemoStep.SLOWDOWN;
        return List.of(item(HOSTING + "/site", "site-001", "Site",
                "name", "Online store",
                "state", "active",
                "health", siteHealth(step),
                "pageSeconds", slow ? 6.4 : 0.8,
                "fastPagesPercent", step.reached(DemoStep.SLOWDOWN) ? 95.7 : 99.9));
    }

    /** The online store's health at a step: {@code Good} or {@code Slow}. */
    static String siteHealth(DemoStep step) {
        return step == DemoStep.SLOWDOWN ? "Slow" : "Good";
    }

    static List<Map<String, Object>> incidents(DemoStep step) {
        if (!step.reached(DemoStep.SLOWDOWN)) {
            return List.of();
        }
        boolean resolved = step.reached(DemoStep.RECOVERED);
        Map<String, Object> incident = item(HOSTING + "/incident", "inc-7781", "Incident",
                "problem", "Pages slow during the sale",
                "cause", "More visitors than two web servers can serve",
                "severity", "major",
                "state", resolved ? "resolved" : "open",
                "startedAt", "2026-12-08T09:12:00Z",
                "site", Map.of("id", "site-001", "href", HOSTING + "/site/site-001"));
        if (resolved) {
            incident.put("resolvedAt", "2026-12-09T16:40:00Z");
        }
        return List.of(incident);
    }

    // Traffic -----------------------------------------------------------------------------------------

    static List<Map<String, Object>> trafficSites(DemoStep step) {
        return List.of(item(TRAFFIC + "/site", "site-001", "TrafficSite",
                "name", "Online store",
                "state", "active",
                "saleRunning", step == DemoStep.SLOWDOWN,
                "usualVisitorsPerDay", 2200));
    }

    /** One record a day, visitors in thousands; the sale days carry the spike. */
    static List<Map<String, Object>> visitors(DemoStep step) {
        List<Map<String, Object>> days = new ArrayList<>();
        double[] normal = { 2.1, 1.9, 2.4, 2.2, 2.6, 2.0, 2.3 };
        for (int day = 1; day <= 7; day++) {
            days.add(day(day, normal[day - 1]));
        }
        if (step.reached(DemoStep.SLOWDOWN)) {
            days.add(day(8, 18.4));
            days.add(day(9, 21.7));
        }
        if (step.reached(DemoStep.RECOVERED)) {
            days.add(day(10, 2.5));
        }
        return days;
    }

    private static Map<String, Object> day(int day, double thousands) {
        String date = String.format("2026-12-%02d", day);
        return item(TRAFFIC + "/day", "day-" + date, "TrafficDay", "date", date, "visitorsThousands", thousands);
    }

    // Servers -----------------------------------------------------------------------------------------

    static List<Map<String, Object>> servers(DemoStep step) {
        List<Map<String, Object>> servers = new ArrayList<>(List.of(
                server("srv-01", "Web server 1", "Web", "Always on", "running"),
                server("srv-02", "Web server 2", "Web", "Always on", "running"),
                server("srv-03", "Database server", "Database", "Always on", "running")));
        if (step.reached(DemoStep.SLOWDOWN)) {
            boolean removed = step.reached(DemoStep.RECOVERED);
            String scaling = removed ? "Added Dec 8 to 9" : "Added Dec 8";
            servers.add(server("srv-04", "Web server 3", "Web", scaling, removed ? "removed" : "running"));
            servers.add(server("srv-05", "Web server 4", "Web", scaling, removed ? "removed" : "running"));
        }
        return servers;
    }

    private static Map<String, Object> server(String id, String name, String role, String scaling, String state) {
        return item(SERVERS + "/server", id, "Server", "name", name, "role", role, "scaling", scaling, "state", state);
    }

    // Billing -----------------------------------------------------------------------------------------

    static List<Map<String, Object>> bills(DemoStep step) {
        double total = charges(step).stream()
                .mapToDouble(charge -> ((Number) amount(charge).get("value")).doubleValue()).sum();
        return List.of(item(BILLING + "/bill", "bill-2026-12", "Bill",
                "billNo", "2026-12",
                "state", step.reached(DemoStep.BILLED) ? "new" : "inProgress",
                "billingPeriod", Map.of("startDateTime", "2026-12-01T00:00:00Z", "endDateTime", "2026-12-31T23:59:59Z"),
                "amount", money(Math.round(total * 100) / 100.0)));
    }

    /** The bill's charges: one per service, plus the extra servers and the credit. */
    static List<Map<String, Object>> charges(DemoStep step) {
        List<Map<String, Object>> charges = new ArrayList<>();
        charges.add(charge("chg-hosting", "Website hosting", "recurring", 120.00));
        charges.add(charge("chg-delivery", "Content delivery", "recurring", 35.00));
        charges.add(charge("chg-backups", "Backups", "recurring", 15.00));
        if (step.reached(DemoStep.BILLED)) {
            charges.add(charge("chg-extra-servers", "Extra servers", "usage", 84.50));
        }
        if (step.reached(DemoStep.CREDITED)) {
            charges.add(charge("chg-slowdown-credit", "Slowdown credit", "credit", -84.50));
        }
        return charges;
    }

    private static Map<String, Object> charge(String id, String name, String type, double amount) {
        return item(BILLING + "/charge", id, "Charge",
                "name", name, "type", type, "bill", Map.of("id", "bill-2026-12", "href", BILLING + "/bill/bill-2026-12"),
                "amount", money(amount));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> amount(Map<String, Object> charge) {
        return (Map<String, Object>) charge.get("amount");
    }

    // Shared ------------------------------------------------------------------------------------------

    private static Map<String, Object> money(double value) {
        return Map.of("unit", "USD", "value", value);
    }

    /** An item with {@code id}, {@code href}, {@code @type}, then the given members in order. */
    static Map<String, Object> item(String collection, String id, String type, Object... members) {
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
