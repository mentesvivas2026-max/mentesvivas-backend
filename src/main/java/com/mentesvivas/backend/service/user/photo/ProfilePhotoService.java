package com.mentesvivas.backend.service.user.photo;

import com.mentesvivas.backend.config.ProfilePhotoProperties;
import com.mentesvivas.backend.dto.user.ProfileResponse;
import com.mentesvivas.backend.entity.user.User;
import com.mentesvivas.backend.exception.common.ResourceNotFoundException;
import com.mentesvivas.backend.exception.patient.ImpossibleValueException;
import com.mentesvivas.backend.mapper.user.UserMapper;
import com.mentesvivas.backend.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProfilePhotoService {

    public static final String PHOTO_PATH = "/api/users/me/photo";

    private final CurrentUser currentUser;
    private final ProfilePhotoStore store;
    private final ProfilePhotoInspector inspector;
    private final ProfilePhotoProperties properties;

    @Transactional
    public ProfileResponse upload(byte[] content) {
        if (content.length == 0) {
            throw new ImpossibleValueException("Envie o arquivo da foto.");
        }
        if (content.length > properties.maxFileSize().toBytes()) {
            throw new ImpossibleValueException("A foto excede o tamanho maximo permitido.");
        }
        String contentType = inspector.inspect(content);
        User user = currentUser.get();
        store.save(user.getId(), contentType, content);
        user.setPhotoUrl(PHOTO_PATH);
        return UserMapper.toProfile(user);
    }

    @Transactional(readOnly = true)
    public ProfilePhotoStore.StoredPhoto find() {
        return store.find(currentUser.get().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Foto nao encontrada."));
    }

    @Transactional
    public ProfileResponse remove() {
        User user = currentUser.get();
        store.delete(user.getId());
        user.setPhotoUrl(null);
        return UserMapper.toProfile(user);
    }
}
