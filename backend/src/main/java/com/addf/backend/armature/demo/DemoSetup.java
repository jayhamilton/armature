package com.addf.backend.armature.demo;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.addf.backend.armature.agent.GadgetLibrary;
import com.addf.backend.armature.board.Board;
import com.addf.backend.armature.board.BoardDetails;
import com.addf.backend.armature.board.BoardRow;
import com.addf.backend.armature.board.BoardService;
import com.addf.backend.armature.board.Created;
import com.addf.backend.armature.board.ExpectedVersion;
import com.addf.backend.armature.board.GadgetInstance;
import com.addf.backend.armature.board.RowLayout;
import com.addf.backend.armature.datasource.EndpointStore;
import com.addf.backend.armature.datasource.EndpointTag;
import com.addf.backend.armature.datasource.EndpointWriteRequest;
import com.addf.backend.armature.identity.ActingAs;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.ActorResolver;
import com.addf.backend.armature.identity.DemoUserReady;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Sets the demo up: the four services' endpoints at startup, and a <em>Customer services</em> board for
 * Alice when the demo users are ready (SPEC-INC-04, decision 7). Each gadget on it reads one service
 * through {@code RestSource}, shaped with {@code select} and {@code map}, and asks to be told of changes
 * ({@code updateMode} {@code push}).
 *
 * <p>Both run again at every start and change nothing the second time: the endpoints have fixed ids,
 * and the board's id comes from Alice's, so a board kept in PostgreSQL is found rather than repeated.
 */
@Component
@ConditionalOnBooleanProperty(name = "armature.demo.enabled", matchIfMissing = true)
class DemoSetup implements InitializingBean {

    /** The demo customer, who gets the board. */
    static final String CUSTOMER = "alice@example.com";

    static final String FIBER_ENDPOINT = "demo-fiber";
    static final String FIVE_G_ENDPOINT = "demo-5g";
    static final String DEVICES_ENDPOINT = "demo-devices";
    static final String BILLING_ENDPOINT = "demo-billing";

    private final EndpointStore endpoints;
    private final BoardService boards;
    private final ActorResolver actors;
    private final GadgetLibrary library;

    DemoSetup(EndpointStore endpoints, BoardService boards, ActorResolver actors, GadgetLibrary library) {
        this.endpoints = endpoints;
        this.boards = boards;
        this.actors = actors;
        this.library = library;
    }

    @Override
    public void afterPropertiesSet() {
        endpoint(FIBER_ENDPOINT, "Fiber (demo)", DemoData.FIBER, "Connection health and outages", "fiber");
        endpoint(FIVE_G_ENDPOINT, "5G (demo)", DemoData.FIVE_G, "Failover lines and data usage", "5g");
        endpoint(DEVICES_ENDPOINT, "Device Management (demo)", DemoData.DEVICES, "Routers and access points", "devices");
        endpoint(BILLING_ENDPOINT, "Billing (demo)", DemoData.BILLING, "Bills and charges by service", "billing");
    }

    @EventListener
    void demoUserReady(DemoUserReady ready) {
        if (CUSTOMER.equals(ready.email())) {
            actors.resolve(ready.userId(), Map.of()).ifPresent(customer -> ActingAs.actor(customer, () -> {
                customerServicesBoard(customer);
                return null;
            }));
        }
    }

    /** The board, once: the four services side by side. Runs as the customer, whose permissions it needs. */
    void customerServicesBoard(Actor customer) {
        String id = UUID.nameUUIDFromBytes(("demo-customer-services:" + customer.userId())
                .getBytes(StandardCharsets.UTF_8)).toString();
        Created<Board> created = boards.create(customer, id, new BoardDetails("Customer services",
                "Fiber, 5G, devices, and billing on one board, from the demo services.", null, null),
                List.of(new BoardRow(null, RowLayout.TWO_COL_EQUAL), new BoardRow(null, RowLayout.TWO_COL_EQUAL)));
        if (!created.isNew()) {
            return;
        }
        String top = created.value().rows().get(0).id();
        String bottom = created.value().rows().get(1).id();
        place(customer, id, top, 0, "StatisticComponent", "Fiber connection",
                Map.of("statLabel", "Main office fiber", "statCaption", "From the fiber service"),
                source(FIBER_ENDPOINT, "/service", "/0", pointers("value", "/serviceCharacteristic/0/value", "label", "/name")));
        place(customer, id, top, 1, "LineChartComponent", "5G data usage (GB)", Map.of(),
                source(FIVE_G_ENDPOINT, "/usage", null, pointers("name", "/usageDate", "value", "/usageCharacteristic/0/value")));
        place(customer, id, bottom, 0, "TableComponent", "Devices", Map.of("tableColumns", "name,connection,failover,firmware"),
                source(DEVICES_ENDPOINT, "/resource", null, pointers("name", "/name", "connection",
                        "/resourceCharacteristic/1/value", "failover", "/resourceCharacteristic/2/value", "firmware",
                        "/resourceCharacteristic/0/value")));
        place(customer, id, bottom, 1, "BarChartComponent", "Charges by service (USD)", Map.of(),
                source(BILLING_ENDPOINT, "/appliedCustomerBillingRate", null, pointers("name", "/name", "value",
                        "/taxExcludedAmount/value")));
    }

    private void place(Actor customer, String boardId, String rowId, int column, String type, String title,
            Map<String, Object> values, Map<String, Object> dataSource) {
        Map<String, Object> properties = new LinkedHashMap<>(library.newGadget(type, title, values));
        properties.put("dataSource", dataSource);
        boards.addGadgetInstance(customer, boardId, new GadgetInstance(null, type, title, rowId, column, 0, properties),
                ExpectedVersion.any());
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

    private void endpoint(String id, String name, String address, String description, String service) {
        endpoints.put(id, new EndpointWriteRequest(name, address, description,
                List.of(new EndpointTag("service", service), new EndpointTag("", "demo")), "none", null, null, null));
    }
}
