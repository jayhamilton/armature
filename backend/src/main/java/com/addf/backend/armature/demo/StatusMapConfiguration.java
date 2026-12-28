package com.addf.backend.armature.demo;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import jakarta.servlet.http.HttpServlet;

/**
 * Runs {@link StatusMapServer}, the demo's third party MCP server, at {@value StatusMapServer#PATH} (SPEC-INC-07,
 * 07a), and {@link SupportEngineersAgent}, its third party A2A agent, at {@value SupportEngineersAgent#PATH} (SPEC-INC-08, 08d). Its transport is registered as a servlet of its own, not as a bean of an MCP type, so Armature's own MCP
 * server configuration never mistakes it for Armature's.
 */
@Configuration
@ConditionalOnBooleanProperty(name = "armature.demo.enabled", matchIfMissing = true)
class StatusMapConfiguration {

    @Bean(destroyMethod = "close")
    StatusMapServer statusMapServer(DemoScenario scenario) {
        return new StatusMapServer(() -> scenario.step() == DemoStep.SLOWDOWN);
    }

    @Bean
    ServletRegistrationBean<HttpServlet> statusMapServlet(StatusMapServer server) {
        ServletRegistrationBean<HttpServlet> registration = new ServletRegistrationBean<>(server.servlet(),
                StatusMapServer.PATH);
        registration.setName("statusMapMcpServer");
        registration.setAsyncSupported(true);
        return registration;
    }

    /** The demo's third party A2A agent (SPEC-INC-08, 08d), served the same way, by a servlet of its own. */
    @Bean(destroyMethod = "close")
    SupportEngineersAgent supportEngineersAgent(DemoScenario scenario) {
        return new SupportEngineersAgent(() -> scenario.step() == DemoStep.SLOWDOWN);
    }

    @Bean
    ServletRegistrationBean<HttpServlet> supportEngineersServlet(SupportEngineersAgent agent) {
        ServletRegistrationBean<HttpServlet> registration = new ServletRegistrationBean<>(agent.servlet(),
                SupportEngineersAgent.PATH, SupportEngineersAgent.PATH + "/*");
        registration.setName("supportEngineersA2aAgent");
        return registration;
    }
}
