package com.mentesvivas.backend.dto.prescription;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record SncrNumbersRequest(
        @NotBlank String accessToken,
        @NotNull @Min(10) @Max(50) Integer quantity
) {
}
