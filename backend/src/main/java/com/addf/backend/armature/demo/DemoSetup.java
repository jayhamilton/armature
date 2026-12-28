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
import com.addf.backend.armature.datasource.DataView;
import com.addf.backend.armature.datasource.DataViewCatalog;
import com.addf.backend.armature.identity.ActingAs;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.ActorResolver;
import com.addf.backend.armature.identity.DemoUserReady;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Sets the demo up: a <em>Customer services</em> board for Alice when the demo users are ready (SPEC-INC-04,
 * decision 7). Each gadget on it shows one of the data views the four demo capabilities contribute
 * (SPEC-INC-05; {@link DemoCapabilities}, SPEC-INC-06), the same queries the assistant answers from.
 *
 * <p>It runs again at every start and changes nothing the second time: the board's id comes from Alice's, so
 * a board kept in PostgreSQL is found rather than repeated.
 */
@Component
@ConditionalOnBooleanProperty(name = "armature.demo.enabled", matchIfMissing = true)
class DemoSetup {

    /** The demo customer, who gets the board. */
    static final String CUSTOMER = "alice@example.com";

    /** The data views the board shows, from the Hosting, Traffic, Servers, and Billing capabilities. */
    static final String HOSTING = "site-speed";
    static final String TRAFFIC = "visitors-by-day";
    static final String SERVERS = "servers";
    static final String CHARGES = "billing-charges";

    private final BoardService boards;
    private final ActorResolver actors;
    private final GadgetLibrary library;
    private final DataViewCatalog views;

    DemoSetup(BoardService boards, ActorResolver actors, GadgetLibrary library, DataViewCatalog views) {
        this.boards = boards;
        this.actors = actors;
        this.library = library;
        this.views = views;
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
                "Hosting, traffic, servers, and billing on one board, from the demo services.", null, null),
                List.of(new BoardRow(null, RowLayout.TWO_COL_EQUAL), new BoardRow(null, RowLayout.TWO_COL_EQUAL)));
        if (!created.isNew()) {
            return;
        }
        String top = created.value().rows().get(0).id();
        String bottom = created.value().rows().get(1).id();
        place(customer, id, top, 0, HOSTING);
        place(customer, id, top, 1, TRAFFIC);
        place(customer, id, bottom, 0, SERVERS);
        place(customer, id, bottom, 1, CHARGES);
    }

    /** A gadget showing one of the demo's data views, so the board and the assistant read the same queries. */
    private void place(Actor customer, String boardId, String rowId, int column, String viewId) {
        DataView view = views.view(viewId).orElseThrow();
        Map<String, Object> properties = new LinkedHashMap<>(library.newGadget(view.gadgetType(), view.title(),
                view.values()));
        properties.put("dataSource", view.dataSource());
        boards.addGadgetInstance(customer, boardId, new GadgetInstance(null, view.gadgetType(), view.title(), rowId,
                column, 0, properties), ExpectedVersion.any());
    }
}
