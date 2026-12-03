package com.mentesvivas.backend.repository.user;

import com.mentesvivas.backend.entity.user.ProfilePhoto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ProfilePhotoRepository extends JpaRepository<ProfilePhoto, UUID> {
}
