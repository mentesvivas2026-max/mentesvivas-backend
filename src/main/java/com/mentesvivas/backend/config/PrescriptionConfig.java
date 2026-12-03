package com.mentesvivas.backend.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@EnableConfigurationProperties({PrescriptionProperties.class, SignatureProperties.class, SncrProperties.class})
public class PrescriptionConfig {
}
