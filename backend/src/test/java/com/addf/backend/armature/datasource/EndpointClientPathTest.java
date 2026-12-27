package com.addf.backend.armature.datasource;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** A path only ever adds to an endpoint's address, whose credential is sent with it (SPEC-INC-14, decision 7). */
class EndpointClientPathTest {

    @ParameterizedTest
    @ValueSource(strings = { "", "/issues", "/issues?state=open&next=../x", "?state=open", "/a..b/c", "/v1/a.b" })
    void aPathUnderTheAddressIsTaken(String path) {
        assertThat(EndpointClient.staysUnder(path)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = { "@other.example/", ".other.example/", ":8443/", "issues", "/../admin", "/a/../../admin",
            "/%2e%2e/admin", "/.%2E/admin", "/a%2f..%2fadmin", "/..\\admin", "/..", "/%5c..%5cadmin" })
    void aPathThatLeavesTheAddressIsRefused(String path) {
        assertThat(EndpointClient.staysUnder(path)).isFalse();
    }
}
