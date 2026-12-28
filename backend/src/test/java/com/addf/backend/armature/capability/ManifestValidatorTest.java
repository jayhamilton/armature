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
    void eventsNameTheirEndpointsAndHubAndHaveAUsableSchema() {
        JsonNode manifest = JSON.readTree("""
                {"@type":"CapabilityManifest","id":"sender","publisher":"p","version":"1.0.0","displayName":"Sender",
                 "engines":{"armature":"^1.3.0"},"activationEvents":["onEvent:order.shipped","onEvent:dev.armature.board.published"],
                 "contributes":{"endpoints":[{"id":"orders","address":"/demo/orders"}],
                   "events":[
                     {"type":"order.shipped","title":"Shipped","affects":["orders"],"hub":{"endpoint":"orders"},
                      "schema":{"type":"object","required":["order"]}},
                     {"type":"Order Lost","title":"Lost"},
                     {"type":"order.late","title":"Late","affects":["billing"],"hub":{"endpoint":"billing","path":"hub"}},
                     {"type":"order.shipped","title":"Twice"},
                     {"type":"order.held","title":"Held","schema":{"type":12}}]}}""");
        assertThat(validator.problems(manifest, false)).extracting(FieldProblem::pointer).containsExactlyInAnyOrder(
                "/contributes/events/1/type", "/contributes/events/2/affects/0", "/contributes/events/2/hub/endpoint",
                "/contributes/events/2/hub/path", "/contributes/events/3/type", "/contributes/events/4/schema");
    }

    @Test
    void skillsNeedATrustedCapabilityWordsAndASkillDocument() {
        String good = "---\\nname: look\\ndescription: Looks.\\n---\\n\\n1. Look.\\n";
        String manifest = """
                {"@type":"CapabilityManifest","id":"teacher","publisher":"p","version":"1.0.0","displayName":"Teacher",
                 "engines":{"armature":"^1.4.0"},"trust":"%s","contributes":{"skills":[%s]}}""";
        String look = "{\"name\":\"look\",\"words\":[\"slowdown\"],\"markdown\":\"" + good + "\"}";

        assertThat(validator.problems(JSON.readTree(manifest.formatted("trusted", look)), false)).isEmpty();
        assertThat(validator.problems(JSON.readTree(manifest.formatted("limited", look)), false))
                .extracting(FieldProblem::pointer).containsExactly("/contributes/skills");
        assertThat(validator.problems(JSON.readTree(manifest.formatted("trusted", """
                {"name":"other","words":["two words"],"markdown":"%s"},
                {"name":"empty","words":[],"markdown":"no front matter"},
                {"name":"long","words":["a"],"markdown":"---\\nname: long\\ndescription: L.\\n---\\n%s"},
                {"name":"file","words":["a"],"path":"skills/file/SKILL.md"}""".formatted(good, "x".repeat(3_001)))), false))
                .extracting(FieldProblem::pointer).containsExactlyInAnyOrder("/contributes/skills/0/words/0",
                        "/contributes/skills/0/markdown", "/contributes/skills/1/words", "/contributes/skills/1/markdown",
                        "/contributes/skills/1/markdown", "/contributes/skills/2/markdown", "/contributes/skills/3/path");
    }

    @Test
    void onEventNeedsADottedType() {
        JsonNode manifest = JSON.readTree("""
                {"@type":"CapabilityManifest","id":"listens","publisher":"p","version":"1.0.0","displayName":"Listens",
                 "engines":{"armature":"^1.3.0"},"activationEvents":["onEvent:shipped"]}""");
        assertThat(validator.problems(manifest, false)).extracting(FieldProblem::pointer)
                .containsExactly("/activationEvents/0");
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
                {"@type":"CapabilityManifest","id":"hosting","publisher":"p","version":"1.0.0","displayName":"Hosting",
                 "engines":{"armature":"^1.0.0"},
                 "contributes":{
                   "endpoints":[{"id":"demo-hosting","address":"/demo/hosting","health":"/service"}],
                   "commands":[{"command":"other.openTicket","title":"Open",
                     "request":{"method":"POST","endpoint":"demo-hosting","path":"/ticket"}}],
                   "gadgets":[{"@type":"SiteHealthGadget","@baseType":"StatisticComponent","title":"Health",
                     "description":"d","dataSource":"nowhere"}],
                   "configuration":{"title":"Hosting","properties":[
                     {"key":"hosting.severity","label":"Severity","controlType":"dropdown"}]}}}""");
        assertThat(validator.problems(manifest, false)).extracting(FieldProblem::pointer).containsExactlyInAnyOrder(
                "/contributes/commands/0/command", "/contributes/gadgets/0/dataSource",
                "/contributes/configuration/properties/0/options");
    }

    private static JsonNode read(String name) throws IOException {
        return JSON.readTree(Files.readString(EXAMPLES.resolve(name)));
    }

    @Test
    void mcpMembersAreChecked() {
        JsonNode manifest = JSON.readTree("""
                {"@type":"CapabilityManifest","id":"mcp","publisher":"p","version":"1.0.0","displayName":"Mcp",
                 "engines":{"armature":"^1.1.0"},"trust":"somewhat",
                 "contributes":{
                   "mcpServers":[{"id":"maps","url":"ftp://maps.example.org/mcp"}],
                   "tools":[{"server":"other","prefix":"9maps"}],
                   "dataSources":[{"id":"o","title":"O","description":"O","gadgetType":"TableComponent",
                     "source":{"@type":"McpToolSource","server":"maps"}}],
                   "gadgets":[
                     {"@type":"BothApp","@baseType":"TableComponent","title":"B","description":"B",
                      "app":{"server":"maps","tool":"t"}},
                     {"@type":"MapApp","title":"M","description":"M",
                      "app":{"server":"elsewhere","tool":"show","origins":["https://tiles.example.org/path"]}}]}}""");
        assertThat(validator.problems(manifest, false)).extracting(FieldProblem::pointer).containsExactlyInAnyOrder(
                "/trust", "/contributes/mcpServers/0/url", "/contributes/tools/0/server", "/contributes/tools/0/prefix",
                "/contributes/dataSources/0/source/tool", "/contributes/gadgets/0", "/contributes/gadgets/1/app/server",
                "/contributes/gadgets/1/app/origins/0");
    }

    @Test
    void aGadgetDrawnByAnMcpAppNeedsNoBaseType() {
        JsonNode manifest = JSON.readTree("""
                {"@type":"CapabilityManifest","id":"maps","publisher":"p","version":"1.0.0","displayName":"Maps",
                 "engines":{"armature":"^1.1.0"},"trust":"limited",
                 "contributes":{"mcpServers":[{"id":"maps","url":"/mcp/maps"}],
                   "tools":[{"server":"maps","include":["list"],"exclude":["delete"]}],
                   "gadgets":[{"@type":"MapApp","title":"Map","description":"A map",
                     "app":{"server":"maps","tool":"show","arguments":{"zoom":3},"origins":["https://tiles.example.org"]}}]}}""");
        assertThat(validator.problems(manifest, false)).isEmpty();
    }

    @Test
    void aShortManifestHasOnlyItsOwnMembers() {
        assertThat(validator.shortProblems(JSON.readTree("""
                {"id":"maps","mcpServer":"https://maps.example.org/mcp","trust":"trusted","displayName":"Maps"}""")))
                .isEmpty();
        assertThat(validator.shortProblems(JSON.readTree("""
                {"id":"Maps","mcpServer":"maps.example.org","trust":"total","version":"1.0.0"}""")))
                .extracting(FieldProblem::pointer).containsExactlyInAnyOrder("/id", "/mcpServer", "/trust", "/version");
        assertThat(validator.problems(JSON.readTree("""
                {"@type":"CapabilityManifest","id":"maps","publisher":"p","version":"1.0.0","displayName":"Maps",
                 "engines":{"armature":"^1.1.0"},"mcpServer":"/mcp"}"""), false))
                .extracting(FieldProblem::pointer).containsExactly("/mcpServer");
    }
}
