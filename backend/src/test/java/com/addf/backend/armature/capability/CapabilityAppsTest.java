package com.addf.backend.armature.capability;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The MCP App trust model's rules (SPEC-INC-07, 07c; ADR-0030): the methods each level lets a view send, the origin
 * allowlist as what both the resource and the manifest name, and the content security policy put before anything
 * the view wrote.
 */
class CapabilityAppsTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final JsonNode META = JSON.readTree("""
            {"ui":{"csp":{"connectDomains":["https://api.example.org"],
                          "resourceDomains":["https://tiles.example.org/"]}}}""");

    @Test
    void eachLevelAllowsMoreMethods() {
        assertThat(CapabilityApps.allowedMethods(Trust.UNTRUSTED)).containsExactlyElementsOf(CapabilityApps.UNTRUSTED_METHODS)
                .doesNotContain("tools/call", "ui/open-link", "ui/message");
        assertThat(CapabilityApps.allowedMethods(Trust.LIMITED)).contains("tools/call").doesNotContain("ui/open-link");
        assertThat(CapabilityApps.allowedMethods(Trust.TRUSTED)).contains("tools/call", "ui/open-link")
                .doesNotContain("ui/message", "ui/update-model-context");
    }

    @Test
    void aViewReachesOnlyOriginsBothTheResourceAndTheManifestName() {
        List<String> manifest = List.of("https://tiles.example.org", "https://other.example.org");
        assertThat(CapabilityApps.origins(Trust.UNTRUSTED, META, manifest)).isEmpty();
        assertThat(CapabilityApps.origins(Trust.LIMITED, META, manifest)).containsExactly("https://tiles.example.org");
        assertThat(CapabilityApps.origins(Trust.TRUSTED, META, List.of())).isEmpty();
        assertThat(CapabilityApps.origins(Trust.TRUSTED, JSON.createObjectNode(), manifest)).isEmpty();
    }

    @Test
    void thePolicyComesFirstAndClosesEverythingElse() {
        String closed = CapabilityApps.csp(List.of());
        assertThat(closed).startsWith("default-src 'none';").contains("connect-src 'none'", "frame-src 'none'",
                "form-action 'none'");
        assertThat(CapabilityApps.csp(List.of("https://tiles.example.org")))
                .contains("connect-src https://tiles.example.org", "img-src data: blob: https://tiles.example.org");

        String withDoctype = CapabilityApps.withPolicy("<!DOCTYPE html>\n<html><head><script>x()</script>", closed);
        assertThat(withDoctype).startsWith("<!DOCTYPE html>\n<meta http-equiv=\"Content-Security-Policy\"");
        assertThat(withDoctype.indexOf("Content-Security-Policy")).isLessThan(withDoctype.indexOf("<script>"));
        assertThat(CapabilityApps.withPolicy("<script>x()</script>", closed))
                .startsWith("<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none';");
    }
}
