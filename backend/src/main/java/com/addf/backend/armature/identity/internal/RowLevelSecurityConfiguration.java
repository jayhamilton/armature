package com.addf.backend.armature.identity.internal;

import javax.sql.DataSource;

import com.addf.backend.armature.identity.ActorResolver;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * On the {@code postgres} profile, the application's {@link DataSource} becomes a {@link TenantDataSource}, so every
 * connection carries the organization its work may see (SPEC-INC-10, 10b).
 */
@Configuration(proxyBeanMethods = false)
@Profile("postgres")
class RowLevelSecurityConfiguration {

    @Bean
    static BeanPostProcessor tenantDataSources(ObjectProvider<ActorResolver> actors) {
        TenantOfThisThread tenant = new TenantOfThisThread(actors);
        return new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String name) {
                return bean instanceof DataSource source && !(bean instanceof TenantDataSource)
                        ? new TenantDataSource(source, tenant) : bean;
            }
        };
    }
}
