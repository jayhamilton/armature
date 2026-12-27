package com.addf.backend.armature.datasource;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * What every {@link EndpointRepository}, {@link DatasetRepository}, and {@link ApprovedHostRepository} adapter must do.
 * Each set of adapters extends this class and supplies fresh, empty repositories.
 */
public abstract class ConnectionRepositoriesContract {

    private static final Instant NOW = Instant.parse("2026-12-27T12:00:00Z");

    public record Repositories(EndpointRepository endpoints, DatasetRepository datasets, ApprovedHostRepository hosts) {
    }

    private Repositories repositories;

    protected abstract Repositories newRepositories();

    @BeforeEach
    void freshRepositories() {
        repositories = newRepositories();
    }

    @Test
    void anEndpointIsKeptChangedAndRemovedWithItsCredential() {
        EndpointRepository endpoints = repositories.endpoints();
        SavedEndpoint saved = endpoints.save(endpoint("one", "default", "Tickets"), "s3cret");
        endpoints.save(endpoint("two", "globex", "Theirs"), null);

        assertThat(endpoints.findById("one")).contains(saved);
        assertThat(endpoints.credential("one")).contains("s3cret");
        assertThat(endpoints.credential("two")).isEmpty();
        assertThat(endpoints.credential("three")).isEmpty();
        assertThat(endpoints.findByOrganization("default")).containsExactly(saved);

        SavedEndpoint changed = endpoints.save(endpoint("one", "default", "Issues"), null);
        assertThat(endpoints.findByOrganization("default")).containsExactly(changed);
        assertThat(endpoints.credential("one")).isEmpty();

        endpoints.deleteById("one");
        assertThat(endpoints.findById("one")).isEmpty();
    }

    @Test
    void aDatasetIsKeptWholeAndListedByName() {
        DatasetRepository datasets = repositories.datasets();
        Dataset counted = datasets.save(dataset("one", "default", "tickets by status", List.of(),
                new Dataset.Summary("count", null, "/status"), Dataset.Shape.points));
        Dataset listed = datasets.save(dataset("two", "default", "All tickets",
                List.of(new Dataset.Column("Key", "/key"), new Dataset.Column("State", "/status")), null, Dataset.Shape.rows));
        datasets.save(dataset("three", "globex", "Theirs", List.of(), null, Dataset.Shape.rows));

        assertThat(datasets.findById("one")).contains(counted);
        assertThat(datasets.findByOrganization("default")).containsExactly(listed, counted);

        Dataset renamed = datasets.save(dataset("two", "default", "Zebra", List.of(), null, Dataset.Shape.rows));
        assertThat(datasets.findByOrganization("default")).containsExactly(counted, renamed);
        datasets.deleteById("one");
        assertThat(datasets.findById("one")).isEmpty();
    }

    @Test
    void aHostIsApprovedOnceForEachOrganization() {
        ApprovedHostRepository hosts = repositories.hosts();
        ApprovedHost first = new ApprovedHost("default", "b.example", "alice", NOW);
        ApprovedHost second = new ApprovedHost("default", "a.example", "alice", NOW);
        hosts.save(first);
        hosts.save(second);
        hosts.save(new ApprovedHost("default", "b.example", "erin", NOW.plusSeconds(60)));

        assertThat(hosts.findByOrganization("default")).containsExactly(second, first);
        assertThat(hosts.find("default", "b.example")).contains(first);
        assertThat(hosts.find("globex", "b.example")).isEmpty();
        hosts.delete("globex", "b.example");
        assertThat(hosts.find("default", "b.example")).isPresent();
        hosts.delete("default", "b.example");
        assertThat(hosts.find("default", "b.example")).isEmpty();
    }

    private static SavedEndpoint endpoint(String id, String organizationId, String name) {
        return new SavedEndpoint(id, organizationId, name, "https://api.example.com", "What people report",
                List.of(new EndpointTag("team", "Support")), "header", "X-Api-Key", null, NOW);
    }

    private static Dataset dataset(String id, String organizationId, String name, List<Dataset.Column> columns,
            Dataset.Summary summarize, Dataset.Shape shape) {
        return new Dataset(id, organizationId, "alice", new Dataset.Definition(name, "", "one", "/issues", "/issues",
                columns, summarize, shape, 60), NOW);
    }
}
