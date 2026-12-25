package com.addf.backend.armature.capability;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.addf.backend.armature.problem.FieldProblem;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The manifest rules (SPEC-INC-06, 06a): the contract's valid example passes, and every rule the invalid one
 * breaks is reported at once, each at its JSON Pointer.
 */
class ManifestValidatorTest {

    private static final Path EXAMPLES = Path.of("../contracts/capabilities/examples");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final ManifestValidator validator = new ManifestValidator();

    @Test
    void theContractsExampleIsValid() throws IOException {
        assertThat(validator.problems(read("weather.json"), false)).isEmpty();
    }

    @Test
    void everyBrokenRuleIsReportedAtItsPointer() throws IOException {
        List<String> pointers = validator.problems(read("invalid.json"), false).stream().map(FieldProblem::pointer).toList();
        assertThat(pointers).contains("/id", "/publisher", "/version", "/activationEvents/0",
                "/contributes/commands/0/request/method", "/contributes/commands/0/request/endpoint",
                "/contributes/commands/0/request/path", "/contributes/menus/gadget~1header/0/command",
                "/contributes/menus/gadget~1header/0/when");
    }

    @Test
    void unknownMembersMenuLocationsAndDuplicateIdsAreRefused() {
        JsonNode manifest = JSON.readTree("""
                {"@type":"CapabilityManifest","id":"twice","publisher":"p","version":"1.0.0","displayName":"Twice",
                 "engines":{"armature":"^1.0.0"},"activationEvent":["onStartup"],
                 "contributes":{"help":[{"slug":"a","title":"A","markdown":"x"},{"slug":"a","title":"B","markdown":"y"}],
                   "menus":{"board/toolbar":[]}}}""");
        assertThat(validator.problems(manifest, false)).extracting(FieldProblem::pointer)
                .containsExactlyInAnyOrder("/activationEvent", "/contributes/help/1/slug", "/contributes/menus/board~1toolbar");
    }

    @Test
    void aHelpPathIsReadOnlyFromAFolder() {
        JsonNode manifest = JSON.readTree("""
                {"@type":"CapabilityManifest","id":"pages","publisher":"p","version":"1.0.0","displayName":"Pages",
                 "engines":{"armature":"^1.0.0"},
                 "contributes":{"help":[{"slug":"one","title":"One","path":"help/one.md"}]}}""");
        assertThat(validator.problems(manifest, false)).extracting(FieldProblem::pointer)
                .containsExactly("/contributes/help/0/path");
        assertThat(validator.problems(manifest, true)).isEmpty();
    }

    @Test
    void commandsAreNamedAfterTheirCapabilityAndReferencesMustBeDeclared() {
        JsonNode manifest = JSON.readTree("""
                {"@type":"CapabilityManifest","id":"fiber","publisher":"p","version":"1.0.0","displayName":"Fiber",
                 "engines":{"armature":"^1.0.0"},
                 "contributes":{
                   "endpoints":[{"id":"demo-fiber","address":"/demo/fiber","health":"/service"}],
                   "commands":[{"command":"other.openTicket","title":"Open",
                     "request":{"method":"POST","endpoint":"demo-fiber","path":"/troubleTicket"}}],
                   "gadgets":[{"@type":"ConnectionHealthGadget","@baseType":"StatisticComponent","title":"Health",
                     "description":"d","dataSource":"nowhere"}],
                   "configuration":{"title":"Fiber","properties":[
                     {"key":"fiber.severity","label":"Severity","controlType":"dropdown"}]}}}""");
        assertThat(validator.problems(manifest, false)).extracting(FieldProblem::pointer).containsExactlyInAnyOrder(
                "/contributes/commands/0/command", "/contributes/gadgets/0/dataSource",
                "/contributes/configuration/properties/0/options");
    }

    private static JsonNode read(String name) throws IOException {
        return JSON.readTree(Files.readString(EXAMPLES.resolve(name)));
    }
}
