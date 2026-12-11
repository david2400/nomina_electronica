package com.essenza.nomina_electronica.solicitud.aplicacion;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PropiedadesSolicitudes.class)
class ConfiguracionSolicitudes {

    static final String EJECUTOR = "hiloSolicitudes";

    /** Un solo hilo: las solicitudes se procesan de a una. */
    @Bean(name = EJECUTOR, defaultCandidate = false)
    ThreadPoolTaskExecutor hiloSolicitudes() {
        ThreadPoolTaskExecutor ejecutor = new ThreadPoolTaskExecutor();
        ejecutor.setCorePoolSize(1);
        ejecutor.setMaxPoolSize(1);
        ejecutor.setQueueCapacity(10);
        ejecutor.setThreadNamePrefix("solicitudes-");
        ejecutor.setWaitForTasksToCompleteOnShutdown(false);
        return ejecutor;
    }
}
