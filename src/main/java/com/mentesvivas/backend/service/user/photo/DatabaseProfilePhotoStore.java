package com.mentesvivas.backend.service.user.photo;

import com.mentesvivas.backend.entity.user.ProfilePhoto;
import com.mentesvivas.backend.repository.user.ProfilePhotoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class DatabaseProfilePhotoStore implements ProfilePhotoStore {

    private final ProfilePhotoRepository repository;

    @Override
    public void save(UUID userId, String contentType, byte[] content) {
        ProfilePhoto photo = repository.findById(userId).orElseGet(ProfilePhoto::new);
        photo.setUserId(userId);
        photo.setContentType(contentType);
        photo.setContent(content);
        repository.save(photo);
    }

    @Override
    public Optional<StoredPhoto> find(UUID userId) {
        return repository.findById(userId).map(photo -> new StoredPhoto(photo.getContentType(), photo.getContent()));
    }

    @Override
    public void delete(UUID userId) {
        repository.findById(userId).ifPresent(repository::delete);
    }
}
