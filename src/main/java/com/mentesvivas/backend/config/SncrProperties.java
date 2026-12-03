package com.mentesvivas.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

@ConfigurationProperties("app.sncr")
public record SncrProperties(
        Mode mode,
        @DefaultValue("") String baseUrl,
        @DefaultValue("") String tokenUrl,
        @DefaultValue("") String clientId,
        @DefaultValue("") String clientSecret,
        @DefaultValue("NRB") String receiptType,
        @DefaultValue("50") int batchSize,
        @DefaultValue("10s") Duration timeout
) {

    public enum Mode {
        UNAVAILABLE,
        SIMULATED,
        ANVISA
    }
}
