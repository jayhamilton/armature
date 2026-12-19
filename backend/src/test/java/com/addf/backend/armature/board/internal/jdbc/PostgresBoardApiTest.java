package com.addf.backend.armature.board.internal.jdbc;

import static com.addf.backend.armature.problem.ProblemAssertions.expectProblem;
import static org.assertj.core.api.Assertions.assertThat;

import com.addf.backend.armature.PostgresTest;
import com.addf.backend.armature.board.BoardRepository;
import com.addf.backend.armature.problem.ProblemType;
import com.addf.backend.armature.tmf.PatchStrategy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.addf.backend.armature.identity.SignedInClients;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The board API end to end on the {@code postgres} profile: JSONB properties, ETags, and a conflict. */
class PostgresBoardApiTest extends PostgresTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    WebApplicationContext context;

    @Autowired
    BoardRepository repository;

    RestTestClient client;

    @BeforeEach
    void bindClient() {
        client = new SignedInClients(context).as(SignedInClients.ALICE);
    }

    @Test
    void thePostgresAdapterIsTheOneInUse() {
        assertThat(repository).isInstanceOf(JdbcBoardRepository.class);
    }

    @Test
    void aBoardWithAGadgetRoundTripsThroughPostgres() {
        JsonNode board = body(client.post().uri("/board").contentType(MediaType.APPLICATION_JSON)
                .body("{\"title\": \"Billing\", \"rows\": [{\"structure\": \"two_col_equal\"}]}").exchange());
        String boardId = board.get("id").asString();
        String rowId = board.get("rows").get(0).get("id").asString();

        JsonNode gadget = body(client.post().uri("/gadgetInstance").contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {"@type": "TableGadget", "title": "Charges", "board": {"id": "%s"}, "row": {"id": "%s"},
                         "column": 1, "properties": {"pageSize": 10, "columns": ["service", "amount"], "note": null}}
                        """.formatted(boardId, rowId)).exchange());

        JsonNode read = body(client.get().uri(gadget.get("href").asString()).exchange());
        assertThat(read.get("properties").get("pageSize").asInt()).isEqualTo(10);
        assertThat(read.get("properties").get("columns").get(1).asString()).isEqualTo("amount");
        assertThat(read.get("properties").has("note")).isTrue();
        assertThat(read.get("column").asInt()).isEqualTo(1);

        var merged = client.patch().uri("/board/{id}", boardId)
                .contentType(MediaType.parseMediaType(PatchStrategy.MERGE_PATCH_JSON)).header("If-Match", "\"2\"")
                .body("{\"icon\": \"receipt\"}").exchange();
        merged.expectStatus().isOk().expectHeader().valueEquals("ETag", "\"3\"");

        expectProblem(client.patch().uri("/board/{id}", boardId)
                .contentType(MediaType.parseMediaType(PatchStrategy.MERGE_PATCH_JSON)).header("If-Match", "\"2\"")
                .body("{\"icon\": \"star\"}").exchange(), ProblemType.BOARD_VERSION_CONFLICT);
        assertThat(body(client.get().uri("/board/{id}", boardId).exchange()).get("icon").asString())
                .isEqualTo("receipt");
    }

    private static JsonNode body(RestTestClient.ResponseSpec response) {
        return JSON.readTree(response.expectBody(String.class).returnResult().getResponseBody());
    }
}
