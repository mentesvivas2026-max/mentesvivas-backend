package com.mentesvivas.backend.service.user.photo;

import com.mentesvivas.backend.config.ProfilePhotoProperties;
import com.mentesvivas.backend.entity.user.Role;
import com.mentesvivas.backend.entity.user.User;
import com.mentesvivas.backend.exception.common.ResourceNotFoundException;
import com.mentesvivas.backend.exception.patient.ImpossibleValueException;
import com.mentesvivas.backend.security.CurrentUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.util.unit.DataSize;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProfilePhotoServiceTest {

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2, 3};

    @Mock
    private CurrentUser currentUser;
    @Mock
    private ProfilePhotoStore store;

    private ProfilePhotoService service;
    private User user;

    @BeforeEach
    void setUp() {
        service = new ProfilePhotoService(currentUser, store, new ProfilePhotoInspector(),
                new ProfilePhotoProperties(DataSize.ofBytes(10)));
        user = new User();
        user.setId(UUID.randomUUID());
        user.setFullName("Mara");
        user.setEmail("mara@exemplo.com");
        user.setRole(Role.PATIENT);
        lenient().when(currentUser.get()).thenReturn(user);
    }

    @Test
    void uploadStoresThePhotoAndPointsTheProfileToIt() {
        var response = service.upload(JPEG);

        verify(store).save(user.getId(), "image/jpeg", JPEG);
        assertThat(response.photoUrl()).isEqualTo(ProfilePhotoService.PHOTO_PATH);
        assertThat(user.getPhotoUrl()).isEqualTo(ProfilePhotoService.PHOTO_PATH);
    }

    @Test
    void emptyOversizedAndNonImageFilesAreRejected() {
        assertThatThrownBy(() -> service.upload(new byte[0])).isInstanceOf(ImpossibleValueException.class);
        assertThatThrownBy(() -> service.upload(new byte[11])).isInstanceOf(ImpossibleValueException.class);
        assertThatThrownBy(() -> service.upload("texto".getBytes())).isInstanceOf(ImpossibleValueException.class);

        verify(store, never()).save(any(), any(), any());
        assertThat(user.getPhotoUrl()).isNull();
    }

    @Test
    void findFailsWhenThereIsNoPhoto() {
        when(store.find(user.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.find()).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void removeDeletesThePhotoAndClearsTheLink() {
        user.setPhotoUrl(ProfilePhotoService.PHOTO_PATH);

        var response = service.remove();

        verify(store).delete(user.getId());
        assertThat(response.photoUrl()).isNull();
        assertThat(user.getPhotoUrl()).isNull();
    }
}
