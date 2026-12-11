package com.essenza.nomina_electronica.compartido.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Solo la aplicación PHP puede llamar la API, con la clave compartida de NOMINA_API_KEY en la
 * cabecera X-Api-Key. El chequeo de salud queda abierto para el monitoreo.
 * El servicio no arranca si la clave no está configurada o es corta.
 */
@Configuration(proxyBeanMethods = false)
class ConfiguracionSeguridad {

    private static final int LARGO_MINIMO_CLAVE = 32;

    @Bean
    SecurityFilterChain seguridad(HttpSecurity http, @Value("${app.seguridad.api-key:}") String clave)
            throws Exception {
        if (clave.length() < LARGO_MINIMO_CLAVE) {
            throw new IllegalStateException("Falta NOMINA_API_KEY (app.seguridad.api-key) o tiene menos de "
                    + LARGO_MINIMO_CLAVE + " caracteres.");
        }
        http
                .csrf(csrf -> csrf.disable())
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(new FiltroClaveApi(clave), UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers("/api/**").hasRole("PHP")
                        .anyRequest().denyAll());
        return http.build();
    }

    /** Evita que Spring Boot cree el usuario por defecto con contraseña generada. */
    @Bean
    UserDetailsService sinUsuarios() {
        return new InMemoryUserDetailsManager();
    }
}
