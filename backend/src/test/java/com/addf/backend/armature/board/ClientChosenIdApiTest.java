package com.addf.backend.armature.board;

import static com.addf.backend.armature.problem.ProblemAssertions.expectProblem;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.addf.backend.armature.ApiTest;
import com.addf.backend.armature.identity.SignedInClients;
import com.addf.backend.armature.problem.ProblemType;
import tools.jackson.databind.JsonNode;

/**
 * A local first client chooses the ids of what it creates, and may send a create again when it lost
 * the answer (INC-01d1, SPEC-INC-01d decision 2).
 */
class ClientChosenIdApiTest extends ApiTest {

    @Test
    void aBoardCreatedWithAChosenIdCanBeCreatedAgainHarmlessly() {
        String id = UUID.randomUUID().toString();
        String rowId = UUID.randomUUID().toString();
        String body = "{\"id\":\"" + id + "\",\"title\":\"Offline\",\"description\":\"client-ids\","
                + "\"rows\":[{\"id\":\"" + rowId + "\",\"structure\":\"one_col\"}]}";
        JsonNode created = post(client, "/board", body, null).expectStatus().isCreated()
                .expectHeader().location("/board/" + id)
                .expectBody(JsonNode.class).returnResult().getResponseBody();
        assertThat(created.get("id").asString()).isEqualTo(id);
        assertThat(created.get("rows").get(0).get("id").asString()).isEqualTo(rowId);

        client.patch().uri("/board/" + id).contentType(MediaType.valueOf("application/merge-patch+json"))
                .header("If-Match", "\"1\"").body("{\"title\":\"Renamed\"}").exchange().expectStatus().isOk();
        post(client, "/board", body, null).expectStatus().isOk().expectHeader().valueEquals("ETag", "\"2\"")
                .expectBody().jsonPath("$.title").isEqualTo("Renamed");
    }

    @Test
    void aRowOrGadgetCreatedAgainWithItsIdIsReturnedEvenFromAnOlderVersionAndDeletesNameTheNewVersion() {
        JsonNode board = post(client, "/board", "{\"title\":\"Rows\",\"description\":\"client-ids\"}", null)
                .expectStatus().isCreated().expectBody(JsonNode.class).returnResult().getResponseBody();
        String boardId = board.get("id").asString();
        String rowId = UUID.randomUUID().toString();
        String row = "{\"id\":\"" + rowId + "\",\"structure\":\"two_col_equal\"}";
        post(client, "/board/" + boardId + "/row", row, "\"1\"").expectStatus().isCreated()
                .expectBody().jsonPath("$.id").isEqualTo(rowId);
        // The retry still says version 1; the row is there, so it answers 200 instead of 412.
        post(client, "/board/" + boardId + "/row", row, "\"1\"").expectStatus().isOk()
                .expectBody().jsonPath("$.id").isEqualTo(rowId);

        String gadgetId = UUID.randomUUID().toString();
        String gadget = "{\"id\":\"" + gadgetId + "\",\"@type\":\"TextGadget\",\"title\":\"Note\",\"board\":{\"id\":\""
                + boardId + "\"},\"row\":{\"id\":\"" + rowId + "\"},\"column\":1}";
        post(client, "/gadgetInstance", gadget, "\"2\"").expectStatus().isCreated()
                .expectHeader().location("/gadgetInstance/" + gadgetId);
        post(client, "/gadgetInstance", gadget, "\"2\"").expectStatus().isOk()
                .expectBody().jsonPath("$.id").isEqualTo(gadgetId).jsonPath("$.column").isEqualTo(1);

        JsonNode other = post(client, "/board", "{\"title\":\"Other\",\"description\":\"client-ids\","
                + "\"rows\":[{\"structure\":\"one_col\"}]}", null).expectStatus().isCreated()
                .expectBody(JsonNode.class).returnResult().getResponseBody();
        String elsewhere = gadget.replace(boardId, other.get("id").asString())
                .replace(rowId, other.get("rows").get(0).get("id").asString());
        expectProblem(post(client, "/gadgetInstance", elsewhere, null), ProblemType.INVALID_REQUEST)
                .jsonPath("$.errors[0].pointer").isEqualTo("/id");

        // Deleting a gadget or a row answers with the board's new version, for the client's next change.
        client.delete().uri("/gadgetInstance/" + gadgetId).header("If-Match", "\"3\"").exchange()
                .expectStatus().isNoContent().expectHeader().valueEquals("ETag", "\"4\"");
        client.delete().uri("/board/" + boardId + "/row/" + rowId).header("If-Match", "\"4\"").exchange()
                .expectStatus().isNoContent().expectHeader().valueEquals("ETag", "\"5\"");
    }

    @Test
    void aChosenIdMustBeAUuidAndNotSomeoneElsesBoard() {
        expectProblem(post(client, "/board", "{\"id\":\"my-board\",\"title\":\"Bad id\"}", null),
                ProblemType.INVALID_REQUEST).jsonPath("$.errors[0].pointer").isEqualTo("/id");

        JsonNode carols = post(signedIn.as(SignedInClients.CAROL), "/board",
                "{\"title\":\"Globex only\",\"description\":\"client-ids\"}", null)
                .expectStatus().isCreated().expectBody(JsonNode.class).returnResult().getResponseBody();
        expectProblem(post(client, "/board", "{\"id\":\"" + carols.get("id").asString() + "\",\"title\":\"Mine?\"}",
                null), ProblemType.INVALID_REQUEST).jsonPath("$.errors[0].pointer").isEqualTo("/id");
    }

    private static RestTestClient.ResponseSpec post(RestTestClient as, String uri, String body, String ifMatch) {
        var request = as.post().uri(uri).contentType(MediaType.APPLICATION_JSON);
        if (ifMatch != null) {
            request = request.header("If-Match", ifMatch);
        }
        return request.body(body).exchange();
    }
}
