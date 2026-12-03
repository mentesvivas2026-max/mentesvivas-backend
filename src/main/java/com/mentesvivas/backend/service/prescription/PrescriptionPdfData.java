package com.mentesvivas.backend.service.prescription;

import com.mentesvivas.backend.entity.prescription.DocumentKind;
import com.mentesvivas.backend.entity.prescription.PrescriptionItem;
import com.mentesvivas.backend.entity.prescription.PrescriptionType;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record PrescriptionPdfData(
        DocumentKind kind,
        PrescriptionType type,
        String patientName,
        LocalDate patientBirthDate,
        String doctorName,
        String doctorCrm,
        String doctorCrmState,
        Instant issuedAt,
        Instant validUntil,
        String orientations,
        List<PrescriptionItem> items,
        String verificationUrl,
        String verificationCode,
        String sncrNumber,
        boolean simulated
) {
}
