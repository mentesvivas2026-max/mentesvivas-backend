package com.mentesvivas.backend.dto.user;

import com.mentesvivas.backend.util.Normalization;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @Pattern(regexp = "^\\d{10,11}$", message = "informe DDD e numero, apenas digitos") String phone,
        @Size(max = 500) @Pattern(regexp = PhotoUrl.REGEX, message = PhotoUrl.MESSAGE) String photoUrl
) {

    public UpdateProfileRequest {
        phone = Normalization.phone(phone);
        photoUrl = PhotoUrl.normalize(photoUrl);
    }
}
