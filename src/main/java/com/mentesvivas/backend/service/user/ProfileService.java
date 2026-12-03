package com.mentesvivas.backend.service.user;

import com.mentesvivas.backend.dto.user.ProfileResponse;
import com.mentesvivas.backend.dto.user.UpdateProfileRequest;
import com.mentesvivas.backend.entity.user.User;
import com.mentesvivas.backend.mapper.user.UserMapper;
import com.mentesvivas.backend.security.CurrentUser;
import com.mentesvivas.backend.service.user.photo.ProfilePhotoStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProfileService {

    private final CurrentUser currentUser;
    private final ProfilePhotoStore photoStore;

    @Transactional(readOnly = true)
    public ProfileResponse get() {
        return UserMapper.toProfile(currentUser.get());
    }

    @Transactional
    public ProfileResponse update(UpdateProfileRequest request) {
        User user = currentUser.get();

        if (request.phone() != null) {
            user.setPhone(request.phone());
        }
        if (request.photoUrl() != null) {
            photoStore.delete(user.getId());
            user.setPhotoUrl(request.photoUrl().isEmpty() ? null : request.photoUrl());
        }
        return UserMapper.toProfile(user);
    }
}
