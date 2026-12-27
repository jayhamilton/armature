package com.addf.backend.armature.datasource;

import static com.addf.backend.armature.datasource.GadgetDataApiTest.body;
import static com.addf.backend.armature.problem.ProblemAssertions.expectProblem;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.addf.backend.armature.ApiTest;
import com.addf.backend.armature.identity.SignedInClients;
import com.addf.backend.armature.problem.ProblemType;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.JsonNode;

/** Hosts approved on screen (SPEC-INC-14, 14c). Names are looked up in a table here, not on the network. */
@Import(ApprovedHostApiTest.Names.class)
@TestPropertySource(properties = "armature.datasource.allowed-hosts=intranet.example,metadata.example")
class ApprovedHostApiTest extends ApiTest {

    /** What each name points at. {@code localhost} is said to be public, so that a stand in service can be read. */
    private static final Map<String, String> ADDRESSES = new ConcurrentHashMap<>();

    @TestConfiguration
    static class Names {
        @Bean
        @Primary
        PublicAddresses namesFromATable() {
            return new PublicAddresses() {
                @Override
                protected List<InetAddress> lookUp(String host) {
                    try {
                        String address = ADDRESSES.get(host);
                        return address == null ? List.of() : List.of(InetAddress.getByName(address));
                    } catch (IOException e) {
                        throw new IllegalStateException(e);
                    }
                }
            };
        }
    }

    private HttpServer service;

    @BeforeEach
    void names() throws IOException {
        ADDRESSES.clear();
        ADDRESSES.putAll(Map.of("localhost", "8.8.8.8", "api.example.com", "8.8.4.4", "printer.example", "192.168.1.9",
                "intranet.example", "10.0.0.5", "metadata.example", "169.254.169.254"));
        service = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        service.createContext("/", exchange -> {
            byte[] answer = "[1,2]".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, answer.length);
            exchange.getResponseBody().write(answer);
            exchange.close();
        });
        service.start();
    }

    @AfterEach
    void withdrawEverything() {
        service.stop(0);
        for (String person : List.of(SignedInClients.ALICE, SignedInClients.CAROL)) {
            body(signedIn.as(person).get().uri("/approvedHost?configured=false").exchange()).forEach(host ->
                    signedIn.as(person).delete().uri(host.get("href").asString()).exchange());
        }
    }

    @Test
    void aHostIsReadOnceApprovedAndOnlyByTheOrganizationThatDid() {
        expectProblem(test(SignedInClients.ALICE, address()), ProblemType.DATA_SOURCE_INVALID);

        RestTestClient.ResponseSpec response = approve(SignedInClients.ALICE, " LocalHost ").expectStatus().isCreated();
        JsonNode approved = body(response);
        assertThat(approved.get("id").asString()).isEqualTo("localhost");
        assertThat(approved.at("/approvedBy/@type").asString()).isEqualTo("User");
        assertThat(approved.at("/_links/arm:remove/href").asString()).isEqualTo("/approvedHost/localhost");
        client.get().uri("/approvedHost/localhost").exchange().expectStatus().isOk();

        assertThat(body(test(SignedInClients.ERIN, address())).at("/value/1").asInt()).isEqualTo(2);
        expectProblem(test(SignedInClients.CAROL, address()), ProblemType.DATA_SOURCE_INVALID);
        assertThat(body(signedIn.as(SignedInClients.CAROL).get().uri("/approvedHost").exchange()).toString())
                .doesNotContain("localhost");
        expectProblem(signedIn.as(SignedInClients.CAROL).delete().uri("/approvedHost/localhost").exchange(),
                ProblemType.RESOURCE_NOT_FOUND);

        client.delete().uri("/approvedHost/localhost").exchange().expectStatus().isNoContent();
        assertThat(body(client.get().uri("/auditEvent?action=approvedHost.create,approvedHost.delete").exchange()).toString())
                .contains("approvedHost.create", "approvedHost.delete", "localhost");
        expectProblem(test(SignedInClients.ALICE, address()), ProblemType.DATA_SOURCE_INVALID);
    }

    @Test
    void aNameThatLaterPointsInsideTheNetworkIsNoLongerRead() {
        approve(SignedInClients.ALICE, "localhost").expectStatus().isCreated();
        test(SignedInClients.ALICE, address()).expectStatus().isOk();
        ADDRESSES.put("localhost", "127.0.0.1");
        expectProblem(test(SignedInClients.ALICE, address()), ProblemType.DATA_SOURCE_INVALID);
    }

    @Test
    void onlyAPublicHostNameCanBeApproved() {
        for (String host : List.of("printer.example", "metadata.example", "unknown.example", "https://api.example.com",
                "api.example.com/v2", "user@api.example.com", "[2606:4700:4700::1111]", "")) {
            expectProblem(approve(SignedInClients.ALICE, host), ProblemType.INVALID_REQUEST)
                    .jsonPath("$.errors[0].pointer").isEqualTo("/host");
        }
    }

    @Test
    void whatTheOperatorAllowsIsListedAndCannotBeRemoved() {
        approve(SignedInClients.ALICE, "api.example.com").expectStatus().isCreated();
        var list = client.get().uri("/approvedHost").exchange().expectStatus().isOk();
        assertThat(list.returnResult(String.class).getResponseHeaders().getFirst(HttpHeaders.LINK)).contains("arm:create");
        JsonNode hosts = body(client.get().uri("/approvedHost").exchange());
        assertThat(hosts.findValuesAsString("host")).containsExactly("intranet.example", "metadata.example",
                "api.example.com");
        assertThat(hosts.at("/0/configured").asBoolean()).isTrue();
        assertThat(hosts.at("/0/_links").has("arm:remove")).isFalse();
        expectProblem(client.delete().uri("/approvedHost/intranet.example").exchange(), ProblemType.RESOURCE_NOT_FOUND);
    }

    @Test
    void theOperatorMayAllowAPrivateHostButNotALinkLocalOne() {
        assertThat(body(test(SignedInClients.ALICE, "http://metadata.example/latest")).get("detail").asString())
                .contains("link local");
        // Allowed, so it is tried: there is no such host outside this test's table.
        expectProblem(test(SignedInClients.ALICE, "http://intranet.example/"), ProblemType.DATA_SOURCE_UNAVAILABLE);
    }

    @Test
    void someoneWhoMayNotConnectServicesNeitherSeesNorApprovesHosts() {
        expectProblem(signedIn.anonymous().get().uri("/approvedHost").exchange(), ProblemType.AUTHENTICATION_REQUIRED);
        expectProblem(signedIn.as(SignedInClients.BOB).get().uri("/approvedHost").exchange(), ProblemType.NOT_PERMITTED);
        expectProblem(approve(SignedInClients.BOB, "api.example.com"), ProblemType.NOT_PERMITTED);
        expectProblem(signedIn.as(SignedInClients.BOB).delete().uri("/approvedHost/api.example.com").exchange(),
                ProblemType.NOT_PERMITTED);
    }

    private String address() {
        return "http://localhost:" + service.getAddress().getPort() + "/numbers";
    }

    private RestTestClient.ResponseSpec approve(String person, String host) {
        return signedIn.as(person).post().uri("/approvedHost").contentType(MediaType.APPLICATION_JSON)
                .body("{\"host\":\"" + host + "\"}").exchange();
    }

    private RestTestClient.ResponseSpec test(String person, String address) {
        return signedIn.as(person).post().uri("/api/endpoints/test").contentType(MediaType.APPLICATION_JSON)
                .body("{\"name\":\"Numbers\",\"address\":\"" + address + "\",\"authType\":\"none\"}").exchange();
    }
}
