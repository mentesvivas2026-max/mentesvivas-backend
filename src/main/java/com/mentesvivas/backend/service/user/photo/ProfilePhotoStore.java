package com.mentesvivas.backend.service.user.photo;

import java.util.Optional;
import java.util.UUID;

public interface ProfilePhotoStore {

    record StoredPhoto(String contentType, byte[] content) {
    }

    void save(UUID userId, String contentType, byte[] content);

    Optional<StoredPhoto> find(UUID userId);

    void delete(UUID userId);
}
