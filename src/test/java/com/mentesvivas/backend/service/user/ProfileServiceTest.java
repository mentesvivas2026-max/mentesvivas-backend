package com.mentesvivas.backend.service.user;

import com.mentesvivas.backend.dto.user.UpdateProfileRequest;
import com.mentesvivas.backend.entity.user.Role;
import com.mentesvivas.backend.entity.user.User;
import com.mentesvivas.backend.security.CurrentUser;
import com.mentesvivas.backend.service.user.photo.ProfilePhotoStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProfileServiceTest {

    @Mock
    private CurrentUser currentUser;
    @Mock
    private ProfilePhotoStore photoStore;

    private ProfileService service;
    private User user;

    @BeforeEach
    void setUp() {
        service = new ProfileService(currentUser, photoStore);
        user = new User();
        user.setId(UUID.randomUUID());
        user.setFullName("Mara");
        user.setEmail("mara@exemplo.com");
        user.setPhone("11999998888");
        user.setBirthDate(LocalDate.of(1950, 3, 10));
        user.setRole(Role.PATIENT);
        user.setEmailConfirmed(true);
        when(currentUser.get()).thenReturn(user);
    }

    @Test
    void nullFieldsAreLeftUntouched() {
        service.update(new UpdateProfileRequest(null, null));

        assertThat(user.getFullName()).isEqualTo("Mara");
        assertThat(user.getPhone()).isEqualTo("11999998888");
        assertThat(user.getBirthDate()).isEqualTo(LocalDate.of(1950, 3, 10));
        assertThat(user.getEmail()).isEqualTo("mara@exemplo.com");
        assertThat(user.isEmailConfirmed()).isTrue();
        verify(photoStore, never()).delete(user.getId());
    }

    @Test
    void phoneIsApplied() {
        var response = service.update(new UpdateProfileRequest("11977776666", null));

        assertThat(response.phone()).isEqualTo("11977776666");
        assertThat(response.fullName()).isEqualTo("Mara");
    }

    @Test
    void photoLinkIsSavedReplacedAndRemovedWithAnEmptyValue() {
        service.update(new UpdateProfileRequest(null, "https://fotos.exemplo.com/mara.jpg"));
        assertThat(user.getPhotoUrl()).isEqualTo("https://fotos.exemplo.com/mara.jpg");

        service.update(new UpdateProfileRequest(null, null));
        assertThat(user.getPhotoUrl()).isEqualTo("https://fotos.exemplo.com/mara.jpg");

        var response = service.update(new UpdateProfileRequest(null, ""));
        assertThat(user.getPhotoUrl()).isNull();
        assertThat(response.photoUrl()).isNull();
    }

    @Test
    void changingThePhotoLinkDiscardsAnUploadedPhoto() {
        service.update(new UpdateProfileRequest(null, "https://fotos.exemplo.com/mara.jpg"));

        verify(photoStore).delete(user.getId());
    }
}
