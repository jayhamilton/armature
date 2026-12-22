package com.addf.backend.armature.answer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import com.addf.backend.armature.ApiTest;
import com.addf.backend.armature.identity.Actor;
import com.addf.backend.armature.identity.ActorResolver;
import com.addf.backend.armature.identity.SignedInClients;
import com.addf.backend.armature.problem.InvalidRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/**
 * {@code /answer} (SPEC-INC-05, 05a): an answer keeps its question, its gadget, and the data as it was
 * read, and only the person who asked can read it.
 */
class AnswerApiTest extends ApiTest {

    @Autowired
    AnswerService answers;

    @Autowired
    ActorResolver actors;

    private Actor alice;

    @BeforeEach
    void alice() {
        alice = actors.resolve(signedIn.userId(SignedInClients.ALICE), Map.of()).orElseThrow();
    }

    @Test
    void anAnswerReadsItsDataSourceOnceAndKeepsWhatItRead() {
        Answer answer = answers.answer(alice, "  How many tickets are open?  ", gadget());

        JsonNode read = client.get().uri("/answer/" + answer.id()).exchange().expectStatus().isOk()
                .expectBody(JsonNode.class).returnResult().getResponseBody();
        assertThat(read.get("@type").asString()).isEqualTo("Answer");
        assertThat(read.get("href").asString()).isEqualTo("/answer/" + answer.id());
        assertThat(read.get("question").asString()).isEqualTo("How many tickets are open?");
        assertThat(read.at("/gadget/type").asString()).isEqualTo("NumberCardComponent");
        assertThat(read.at("/gadget/properties/dataSource/@type").asString()).isEqualTo("StaticJsonSource");
        assertThat(read.at("/value/count").asInt()).isEqualTo(7);
        assertThat(read.at("/_links/self/href").asString()).isEqualTo("/answer/" + answer.id());

        JsonNode list = client.get().uri("/answer?fields=question").exchange().expectStatus().isOk()
                .expectBody(JsonNode.class).returnResult().getResponseBody();
        assertThat(list.get(0).get("id").asString()).isEqualTo(answer.id());
        assertThat(list.get(0).has("value")).isFalse();
    }

    @Test
    void nobodyElseCanReadAnAnswer() {
        Answer answer = answers.answer(alice, "How many tickets are open?", gadget());
        signedIn.as(SignedInClients.BOB).get().uri("/answer/" + answer.id()).exchange().expectStatus().isNotFound();
        signedIn.anonymous().get().uri("/answer/" + answer.id()).exchange().expectStatus().isUnauthorized();
    }

    @Test
    void anAnswerNeedsAQuestionAndADataSource() {
        assertThatThrownBy(() -> answers.answer(alice, " ", new AnswerGadget("NumberCardComponent", "Open", Map.of())))
                .isInstanceOf(InvalidRequestException.class);
    }

    private static AnswerGadget gadget() {
        return new AnswerGadget("NumberCardComponent", "Open tickets", Map.of(
                "gadget", Map.of("componentType", "NumberCardComponent", "title", "Open tickets"),
                "dataSource", Map.of("@type", "StaticJsonSource", "value", Map.of("count", 7))));
    }
}
