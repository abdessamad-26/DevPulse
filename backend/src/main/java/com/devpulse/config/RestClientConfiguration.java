package com.devpulse.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Scope;
import org.springframework.web.client.RestClient;
import org.springframework.observation.ObservationRegistry;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;

/**
 * Provides a fresh RestClient.Builder for each injection point.
 *
 * Spring Boot's RestClient auto-configuration is not guaranteed to be present
 * when only the lower-level REST client dependency is used. Keeping the
 * builder prototype-scoped also prevents request-factory customization for
 * one webhook client from leaking into another client.
 */
@Configuration
public class RestClientConfiguration {

    @Bean
    @Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
    public RestClient.Builder restClientBuilder(ObservationRegistry observationRegistry) {
        return RestClient.builder().observationRegistry(observationRegistry);
    }
}
