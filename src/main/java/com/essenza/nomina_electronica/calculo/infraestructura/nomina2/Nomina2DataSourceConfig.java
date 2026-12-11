package com.essenza.nomina_electronica.calculo.infraestructura.nomina2;

import javax.sql.DataSource;

import com.zaxxer.hikari.HikariDataSource;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Conexión a NOMINA2 (SQL Server), de solo lectura. Se declara con defaultCandidate = false para que la
 * conexión principal (MySQL, spring.datasource) siga siendo la que usan JPA y Flyway.
 */
@Configuration(proxyBeanMethods = false)
class Nomina2DataSourceConfig {

    static final String NOMINA2 = "nomina2";

    @Bean(defaultCandidate = false)
    @Qualifier(NOMINA2)
    @ConfigurationProperties("app.datasource.nomina2")
    DataSourceProperties nomina2DataSourceProperties() {
        return new DataSourceProperties();
    }

    @Bean(defaultCandidate = false)
    @Qualifier(NOMINA2)
    @ConfigurationProperties("app.datasource.nomina2.hikari")
    HikariDataSource nomina2DataSource(@Qualifier(NOMINA2) DataSourceProperties propiedades) {
        return propiedades.initializeDataSourceBuilder().type(HikariDataSource.class).build();
    }

    @Bean(defaultCandidate = false)
    @Qualifier(NOMINA2)
    JdbcClient nomina2JdbcClient(@Qualifier(NOMINA2) DataSource dataSource) {
        return JdbcClient.create(dataSource);
    }
}
