package com.mentesvivas.backend.dto.prescription;

import com.mentesvivas.backend.entity.prescription.PrescriptionType;
import jakarta.validation.constraints.NotBlank;

public record SncrNumbersRequest(
        @NotBlank String accessToken,
        PrescriptionType type,
        Integer quantity
) {

    public PrescriptionType typeOrDefault() {
        return type == null ? PrescriptionType.SPECIAL_CONTROL_B : type;
    }
}
