package com.essenza.nomina_electronica.envio.infraestructura.nominael;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Segunda conexión, a NOMINAEL. Se declara con defaultCandidate = false para que
 * la conexión principal (NOMINA2, spring.datasource) siga siendo la que usan JPA y Flyway.
 * Flyway nunca corre sobre NOMINAEL.
 */
@Configuration(proxyBeanMethods = false)
class NominaelDataSourceConfig {

    static final String NOMINAEL = "nominael";

    @Bean(defaultCandidate = false)
    @Qualifier(NOMINAEL)
    @ConfigurationProperties("app.datasource.nominael")
    DataSource nominaelDataSource() {
        return DataSourceBuilder.create().build();
    }

    @Bean(defaultCandidate = false)
    @Qualifier(NOMINAEL)
    JdbcClient nominaelJdbcClient(@Qualifier(NOMINAEL) DataSource dataSource) {
        return JdbcClient.create(dataSource);
    }
}
