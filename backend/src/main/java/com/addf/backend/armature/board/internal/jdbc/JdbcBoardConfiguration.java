package com.addf.backend.armature.board.internal.jdbc;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.data.jdbc.core.convert.JdbcCustomConversions;
import tools.jackson.databind.json.JsonMapper;

/** Spring Data JDBC settings for boards, on the {@code postgres} profile only. */
@Configuration(proxyBeanMethods = false)
@Profile("postgres")
class JdbcBoardConfiguration {

    @Bean
    JdbcCustomConversions jdbcCustomConversions(JsonMapper mapper) {
        return new JdbcCustomConversions(JsonbConverters.all(mapper));
    }
}
