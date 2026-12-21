package com.addf.backend.armature.agent;

import java.util.List;

import io.modelcontextprotocol.server.McpServerFeatures.SyncResourceSpecification;
import io.modelcontextprotocol.spec.McpSchema;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.addf.backend.armature.help.HelpCatalog;
import com.addf.backend.armature.help.HelpPage;

/**
 * The help catalog as MCP resources (SPEC-INC-03, 03c): every page at {@code help://<section>/<slug>}, as
 * markdown, so an MCP client can read why something was refused the same way the assistant's
 * {@code search_help} does and a person's error page does (ADR-0019: one answer for all three).
 */
@Configuration(proxyBeanMethods = false)
class HelpResources {

    static final String SCHEME = "help://";

    @Bean
    List<SyncResourceSpecification> helpResourceSpecifications(HelpCatalog catalog) {
        return catalog.pages().stream().map(page -> new SyncResourceSpecification(resource(page),
                (exchange, request) -> new McpSchema.ReadResourceResult(List.of(new McpSchema.TextResourceContents(
                        request.uri(), "text/markdown", catalog.page(page.section(), page.slug())
                                .map(HelpPage::markdown).orElse(""))))))
                .toList();
    }

    private static McpSchema.Resource resource(HelpPage page) {
        return McpSchema.Resource.builder()
                .uri(SCHEME + page.section() + "/" + page.slug())
                .name(page.section() + "/" + page.slug())
                .title(page.frontMatter().getOrDefault("title", page.slug()))
                .description(page.frontMatter().getOrDefault("description",
                        "Armature help: " + page.frontMatter().getOrDefault("title", page.slug())))
                .mimeType("text/markdown")
                .build();
    }
}
