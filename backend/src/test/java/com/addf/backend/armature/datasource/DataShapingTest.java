package com.addf.backend.armature.datasource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Counting, adding up, and grouping (SPEC-INC-14, 14b). {@code select} and {@code map} are in {@code GadgetDataApiTest}. */
class DataShapingTest {

    private static final String TICKETS = """
            {"issues":[
              {"state":"open","cost":"0.10","who":{"name":"Ann"}},
              {"state":"done","cost":0.2,"who":null},
              {"state":"open","cost":0.2,"who":{"name":"Ann"}},
              {"state":" ","cost":"n/a"}
            ]}""";

    private final JsonMapper json = JsonMapper.builder().build();
    private final DataShaping shaping = new DataShaping(json);

    @Test
    void rowsAreCountedByAValue() {
        assertThat(shape("{\"measure\":\"count\",\"by\":\"/state\"}"))
                .isEqualTo(json.readTree("[{\"name\":\"open\",\"value\":2},{\"name\":\"done\",\"value\":1},"
                        + "{\"name\":\"(none)\",\"value\":1}]").toString());
        assertThat(shape("{\"measure\":\"count\",\"by\":\"/who/name\"}"))
                .isEqualTo("[{\"name\":\"Ann\",\"value\":2},{\"name\":\"(none)\",\"value\":2}]");
    }

    @Test
    void aNumberIsAddedUpExactlyEvenWhenTheServiceSendsItAsText() {
        assertThat(shape("{\"measure\":\"sum\",\"of\":\"/cost\",\"by\":\"/state\"}"))
                .isEqualTo("[{\"name\":\"open\",\"value\":0.3},{\"name\":\"done\",\"value\":0.2},{\"name\":\"(none)\",\"value\":0}]");
        assertThat(shape("{\"measure\":\"sum\",\"of\":\"/cost\"}")).isEqualTo("0.5");
    }

    @Test
    void withoutAGroupThereIsOneNumber() {
        assertThat(shape("{\"measure\":\"count\"}")).isEqualTo("4");
    }

    @Test
    void whatCannotBeSummarizedSaysWhy() {
        assertThatThrownBy(() -> shape("{\"measure\":\"average\",\"of\":\"/cost\"}"))
                .isInstanceOf(DataSourceInvalidException.class);
        assertThatThrownBy(() -> shape("{\"measure\":\"sum\"}")).isInstanceOf(DataSourceInvalidException.class);
        JsonNode one = json.readTree("{\"total\":3}");
        assertThatThrownBy(() -> shaping.shape(one, new DataSourceSpec(json.readTree("{\"summarize\":{\"measure\":\"count\"}}"))))
                .isInstanceOf(DataSourceInvalidException.class).hasMessageContaining("no list of rows");
    }

    private String shape(String summarize) {
        return shaping.shape(json.readTree(TICKETS),
                new DataSourceSpec(json.readTree("{\"select\":\"/issues\",\"summarize\":" + summarize + "}"))).toString();
    }
}
