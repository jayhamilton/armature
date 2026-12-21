package com.addf.backend.armature.agent;

import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Exposes {@link AgentTools}' {@code @Tool} methods as a {@link ToolCallbackProvider} bean, which is what
 * the MCP server autoconfiguration looks for; without it the tools exist but no MCP client sees them.
 */
@Configuration
public class AgentToolConfig {

    @Bean
    public ToolCallbackProvider agentToolCallbackProvider(AgentTools tools) {
        return MethodToolCallbackProvider.builder().toolObjects(tools).build();
    }
}
