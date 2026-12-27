package com.addf.backend.armature.datasource.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;

import com.addf.backend.armature.PostgresTest;
import com.addf.backend.armature.datasource.ConnectionRepositoriesContract;
import com.addf.backend.armature.datasource.DataSourceUnavailableException;
import com.addf.backend.armature.datasource.SavedEndpoint;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The PostgreSQL adapters pass the same contract as the in memory ones, and never write a credential as it is. */
class JdbcConnectionRepositoriesTest extends PostgresTest {

    @Autowired
    JdbcEndpointRepository endpoints;

    @Autowired
    JdbcDatasetRepository datasets;

    @Autowired
    JdbcApprovedHostRepository hosts;

    @Autowired
    JdbcClient jdbc;

    @Nested
    class Contract extends ConnectionRepositoriesContract {

        @Override
        protected Repositories newRepositories() {
            jdbc.sql("TRUNCATE endpoint, dataset, approved_host").update();
            return new Repositories(endpoints, datasets, hosts);
        }
    }

    @Test
    void theDatabaseHoldsNoCredentialAsItIs() {
        jdbc.sql("TRUNCATE endpoint").update();
        for (String id : List.of("one", "two")) {
            endpoints.save(new SavedEndpoint(id, "default", id, "https://api.example.com", "", List.of(), "header",
                    "X-Api-Key", null, Instant.parse("2026-12-27T12:00:00Z")), "s3cret-" + id);
        }
        assertThat(jdbc.sql("SELECT endpoint::text FROM endpoint").query(String.class).list()).hasSize(2)
                .allSatisfy(row -> assertThat(row).contains("v1:").doesNotContain("s3cret"));

        jdbc.sql("UPDATE endpoint SET credential = (SELECT credential FROM endpoint WHERE id = 'two') WHERE id = 'one'")
                .update();
        assertThat(endpoints.credential("two")).contains("s3cret-two");
        assertThatThrownBy(() -> endpoints.credential("one")).as("moved from another row")
                .isInstanceOf(DataSourceUnavailableException.class);
        assertThat(endpoints.findByOrganization("default")).as("which does not stop the list").hasSize(2);
    }
}
