package com.mentesvivas.backend.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;

@Configuration
@ConditionalOnProperty(name = "app.sncr.mode", havingValue = "ANVISA")
public class SncrClientConfig {

    @Bean
    RestClient sncrRestClient(SncrProperties properties) {
        require(properties.baseUrl(), "app.sncr.base-url");
        return RestClient.builder().baseUrl(properties.baseUrl()).requestFactory(factory(properties)).build();
    }

    @Bean
    RestClient sncrAuthRestClient(SncrProperties properties) {
        require(properties.tokenUrl(), "app.sncr.token-url");
        require(properties.clientId(), "app.sncr.client-id");
        require(properties.clientSecret(), "app.sncr.client-secret");
        return RestClient.builder().requestFactory(factory(properties)).build();
    }

    private JdkClientHttpRequestFactory factory(SncrProperties properties) {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(properties.timeout()).build());
        factory.setReadTimeout(properties.timeout());
        return factory;
    }

    private void require(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " e obrigatorio quando app.sncr.mode=ANVISA.");
        }
    }
}
