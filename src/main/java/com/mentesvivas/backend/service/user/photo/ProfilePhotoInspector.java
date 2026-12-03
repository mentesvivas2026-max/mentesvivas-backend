package com.mentesvivas.backend.service.user.photo;

import com.mentesvivas.backend.exception.patient.ImpossibleValueException;
import org.springframework.stereotype.Component;

@Component
public class ProfilePhotoInspector {

    public String inspect(byte[] content) {
        if (startsWith(content, 0xFF, 0xD8, 0xFF)) {
            return "image/jpeg";
        }
        if (startsWith(content, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)) {
            return "image/png";
        }
        throw new ImpossibleValueException("A foto deve ser uma imagem JPEG ou PNG.");
    }

    private boolean startsWith(byte[] content, int... signature) {
        if (content.length < signature.length) {
            return false;
        }
        for (int index = 0; index < signature.length; index++) {
            if ((content[index] & 0xFF) != signature[index]) {
                return false;
            }
        }
        return true;
    }
}
