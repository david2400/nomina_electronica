package com.essenza.nomina_electronica.envio.infraestructura.nominael;

import javax.sql.DataSource;

import com.zaxxer.hikari.HikariDataSource;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Conexión a NOMINAEL (SQL Server). Se declara con defaultCandidate = false para que la conexión
 * principal (MySQL, spring.datasource) siga siendo la que usan JPA y Flyway. Flyway nunca corre sobre NOMINAEL.
 */
@Configuration(proxyBeanMethods = false)
class NominaelDataSourceConfig {

    static final String NOMINAEL = "nominael";

    @Bean(defaultCandidate = false)
    @Qualifier(NOMINAEL)
    @ConfigurationProperties("app.datasource.nominael")
    DataSourceProperties nominaelDataSourceProperties() {
        return new DataSourceProperties();
    }

    @Bean(defaultCandidate = false)
    @Qualifier(NOMINAEL)
    @ConfigurationProperties("app.datasource.nominael.hikari")
    HikariDataSource nominaelDataSource(@Qualifier(NOMINAEL) DataSourceProperties propiedades) {
        return propiedades.initializeDataSourceBuilder().type(HikariDataSource.class).build();
    }

    @Bean(defaultCandidate = false)
    @Qualifier(NOMINAEL)
    JdbcClient nominaelJdbcClient(@Qualifier(NOMINAEL) DataSource dataSource) {
        return JdbcClient.create(dataSource);
    }
}
