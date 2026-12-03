package com.mentesvivas.backend.dto.clinical;

import java.util.List;

public record DoctorPatientPageResponse(
        List<DoctorPatientListItem> items,
        int page,
        int size,
        long totalItems
) {
}
