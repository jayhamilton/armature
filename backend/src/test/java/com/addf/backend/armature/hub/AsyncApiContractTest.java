package com.addf.backend.armature.hub;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.jmolecules.event.annotation.DomainEvent;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.dataformat.yaml.YAMLMapper;

/**
 * The AsyncAPI document in {@code contracts/asyncapi} and the event schemas stay in step (SPEC-INC-09, 09b): every
 * schema in {@code contracts/events} is a message, every message's schema exists, every {@code @DomainEvent} record's
 * type is listed and sent to subscribers, and every operation's messages are the channel's own.
 */
class AsyncApiContractTest {

    private static final Path CONTRACTS = Path.of("../contracts");
    private static final Path DOCUMENT = CONTRACTS.resolve("asyncapi/armature.asyncapi.yaml");

    private final JsonNode asyncApi = new YAMLMapper().readTree(DOCUMENT.toFile());

    @Test
    void itIsAnAsyncApiThreeDocumentWithBothDirections() {
        assertThat(asyncApi.get("asyncapi").asString()).isEqualTo("3.0.0");
        assertThat(asyncApi.at("/operations/receiveCapabilityEvent/action").asString()).isEqualTo("receive");
        assertThat(asyncApi.at("/operations/sendToSubscriber/action").asString()).isEqualTo("send");
        assertThat(asyncApi.at("/channels/capabilityListener/address").asString())
                .isEqualTo("/listener/capability/{capabilityId}");
    }

    @Test
    void everyEventSchemaIsAMessageAndEveryMessagesSchemaExists() throws IOException {
        Set<String> referenced = new TreeSet<>();
        asyncApi.at("/components/messages").forEach(message -> {
            JsonNode data = message.at("/payload/allOf/1/properties/data/$ref");
            if (!data.isMissingNode()) {
                Path schema = DOCUMENT.getParent().resolve(data.asString()).normalize();
                assertThat(schema).as("the schema of " + message.get("name").asString()).exists();
                assertThat(schema.getFileName().toString()).startsWith(message.get("name").asString() + ".v");
                referenced.add(schema.getFileName().toString());
            }
        });
        try (Stream<Path> schemas = Files.list(CONTRACTS.resolve("events"))) {
            assertThat(referenced).containsExactlyInAnyOrderElementsOf(
                    schemas.map(path -> path.getFileName().toString()).toList());
        }
    }

    @Test
    void everyDomainEventIsSentToSubscribers() throws ReflectiveOperationException {
        Set<String> sent = new TreeSet<>();
        asyncApi.at("/operations/sendToSubscriber/messages").forEach(reference -> {
            String name = reference.get("$ref").asString().substring("#/channels/subscriberCallback/messages/".length());
            sent.add(asyncApi.at("/components/messages/" + name + "/name").asString());
        });
        List<String> types = new ArrayList<>();
        for (JavaClass type : new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.addf.backend.armature")) {
            if (type.isAnnotatedWith(DomainEvent.class)) {
                types.add((String) type.reflect().getField("TYPE").get(null));
            }
        }
        assertThat(types).isNotEmpty();
        assertThat(sent).containsExactlyInAnyOrderElementsOf(types);
    }

    @Test
    void operationsUseTheirChannelsMessages() {
        asyncApi.get("operations").properties().forEach(operation -> {
            String channel = operation.getValue().at("/channel/$ref").asString().substring("#/channels/".length());
            operation.getValue().get("messages").forEach(message -> assertThat(message.get("$ref").asString())
                    .as(operation.getKey()).startsWith("#/channels/" + channel + "/messages/"));
            assertThat(asyncApi.at("/channels/" + channel + "/messages")).as(channel).isNotEmpty();
        });
    }
}
