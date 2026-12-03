package com.mentesvivas.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.sncr")
public record SncrProperties(Mode mode) {

    public enum Mode {
        UNAVAILABLE,
        SIMULATED
    }
}
