package com.mentesvivas.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

@ConfigurationProperties("app.profile-photo")
public record ProfilePhotoProperties(DataSize maxFileSize) {
}
