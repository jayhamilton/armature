package com.addf.backend.armature.hub.internal;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import com.addf.backend.armature.hub.HubSubscription;
import com.addf.backend.armature.hub.HubSubscriptionRepository;
import com.addf.backend.armature.patterns.DesignPattern;
import com.addf.backend.armature.patterns.Pattern;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/** Hub subscriptions in PostgreSQL (migration V10), on the {@code postgres} profile. Plain SQL through {@link JdbcClient}. */
@SecondaryAdapter
@Repository
@Profile("postgres")
@DesignPattern(pattern = Pattern.ADAPTER, role = "Adapter", doc = "docs/patterns/adapter.md")
public class JdbcHubSubscriptionRepository implements HubSubscriptionRepository {

    private static final String SELECT = "SELECT id, organization_id, owner_id, callback, event_types, secret, "
            + "creation_date, last_delivery::text AS last_delivery FROM hub_subscription";

    private final JdbcClient jdbc;
    private final JsonMapper json;

    JdbcHubSubscriptionRepository(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public Optional<HubSubscription> findById(String id) {
        return jdbc.sql(SELECT + " WHERE id = ?").param(id).query(this::subscription).optional();
    }

    @Override
    public List<HubSubscription> findByOwner(String organizationId, String ownerId) {
        return jdbc.sql(SELECT + " WHERE organization_id = ? AND owner_id = ? ORDER BY creation_date")
                .params(organizationId, ownerId).query(this::subscription).list();
    }

    @Override
    public List<HubSubscription> findWanting(String type) {
        return jdbc.sql(SELECT + " WHERE event_types = '' OR position(',' || ? || ',' in ',' || event_types || ',') > 0")
                .param(type).query(this::subscription).list();
    }

    @Override
    public HubSubscription save(HubSubscription subscription) {
        String delivery = subscription.lastDelivery() == null ? null : json.writeValueAsString(subscription.lastDelivery());
        jdbc.sql("INSERT INTO hub_subscription (id, organization_id, owner_id, callback, event_types, secret, "
                + "creation_date, last_delivery) VALUES (?, ?, ?, ?, ?, ?, ?, CAST(? AS jsonb)) ON CONFLICT (id) DO "
                + "UPDATE SET callback = EXCLUDED.callback, event_types = EXCLUDED.event_types, "
                + "last_delivery = EXCLUDED.last_delivery")
                .params(subscription.id(), subscription.organizationId(), subscription.ownerId(), subscription.callback(),
                        String.join(",", new TreeSet<>(subscription.eventTypes())), subscription.secret(),
                        Timestamp.from(subscription.creationDate()), delivery)
                .update();
        return subscription;
    }

    @Override
    public void delete(String id) {
        jdbc.sql("DELETE FROM hub_subscription WHERE id = ?").param(id).update();
    }

    private HubSubscription subscription(ResultSet row, int number) throws SQLException {
        String types = row.getString("event_types");
        Set<String> eventTypes = types.isEmpty() ? Set.of()
                : Arrays.stream(types.split(",")).collect(Collectors.toUnmodifiableSet());
        String delivery = row.getString("last_delivery");
        return new HubSubscription(row.getString("id"), row.getString("organization_id"), row.getString("owner_id"),
                row.getString("callback"), eventTypes, row.getString("secret"),
                row.getTimestamp("creation_date").toInstant(),
                delivery == null ? null : json.readValue(delivery, HubSubscription.Delivery.class));
    }
}
