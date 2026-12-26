package com.addf.backend.armature.demo;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import jakarta.servlet.http.HttpServlet;

/**
 * Runs {@link OutageMapServer}, the demo's third party MCP server, at {@value OutageMapServer#PATH} (SPEC-INC-07,
 * 07a). Its transport is registered as a servlet of its own, not as a bean of an MCP type, so Armature's own MCP
 * server configuration never mistakes it for Armature's.
 */
@Configuration
@ConditionalOnBooleanProperty(name = "armature.demo.enabled", matchIfMissing = true)
class OutageMapConfiguration {

    @Bean(destroyMethod = "close")
    OutageMapServer outageMapServer(DemoScenario scenario) {
        return new OutageMapServer(() -> scenario.step() == DemoStep.OUTAGE);
    }

    @Bean
    ServletRegistrationBean<HttpServlet> outageMapServlet(OutageMapServer server) {
        ServletRegistrationBean<HttpServlet> registration = new ServletRegistrationBean<>(server.servlet(),
                OutageMapServer.PATH);
        registration.setName("outageMapMcpServer");
        registration.setAsyncSupported(true);
        return registration;
    }
}
