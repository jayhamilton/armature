package com.addf.backend.armature.identity.internal;

import java.util.Map;

import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapper;
import org.springframework.ai.mcp.server.webmvc.transport.WebMvcSseServerTransportProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.ServerResponse;
import tools.jackson.databind.json.JsonMapper;

import com.addf.backend.armature.identity.ActingAs;
import com.addf.backend.armature.identity.ActorResolver;

/**
 * Tells the MCP server who each request is from (INC-03c). The MCP endpoints need a bearer token or a
 * session ({@link IdentitySecurityConfiguration}); this transport, otherwise Spring AI's own, resolves the
 * request's person while still on the request's thread and puts them in the MCP transport context under
 * {@link ActingAs#MCP_ACTOR}, because the tool itself runs on another thread with no authentication.
 */
@Configuration(proxyBeanMethods = false)
class McpIdentityConfiguration {

    /**
     * Replaces Spring AI's SSE transport, which then steps aside with its router function and properties, so
     * both are declared here, with the same property names and defaults.
     */
    @Bean
    WebMvcSseServerTransportProvider webMvcSseServerTransportProvider(JsonMapper mapper, ActorResolver actors,
            @Value("${spring.ai.mcp.server.base-url:}") String baseUrl,
            @Value("${spring.ai.mcp.server.sse-endpoint:/sse}") String sseEndpoint,
            @Value("${spring.ai.mcp.server.sse-message-endpoint:/mcp/message}") String messageEndpoint) {
        return WebMvcSseServerTransportProvider.builder()
                .jsonMapper(new JacksonMcpJsonMapper(mapper))
                .baseUrl(baseUrl)
                .sseEndpoint(sseEndpoint)
                .messageEndpoint(messageEndpoint)
                .contextExtractor(request -> Principals.actor(SecurityContextHolder.getContext().getAuthentication(), actors)
                        .map(actor -> McpTransportContext.create(Map.of(ActingAs.MCP_ACTOR, actor)))
                        .orElse(McpTransportContext.EMPTY))
                .build();
    }

    @Bean
    RouterFunction<ServerResponse> webMvcSseServerRouterFunction(WebMvcSseServerTransportProvider transport) {
        return transport.getRouterFunction();
    }
}
