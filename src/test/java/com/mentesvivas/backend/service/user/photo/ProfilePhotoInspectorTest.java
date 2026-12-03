package com.mentesvivas.backend.service.user.photo;

import com.mentesvivas.backend.exception.patient.ImpossibleValueException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProfilePhotoInspectorTest {

    private final ProfilePhotoInspector inspector = new ProfilePhotoInspector();

    @Test
    void recognizesJpegAndPngBySignature() {
        assertThat(inspector.inspect(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1})).isEqualTo("image/jpeg");
        assertThat(inspector.inspect(new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1}))
                .isEqualTo("image/png");
    }

    @Test
    void rejectsPdfTextAndTruncatedContent() {
        assertThatThrownBy(() -> inspector.inspect("%PDF-1.7".getBytes())).isInstanceOf(ImpossibleValueException.class);
        assertThatThrownBy(() -> inspector.inspect("texto".getBytes())).isInstanceOf(ImpossibleValueException.class);
        assertThatThrownBy(() -> inspector.inspect(new byte[]{(byte) 0xFF})).isInstanceOf(ImpossibleValueException.class);
    }
}
