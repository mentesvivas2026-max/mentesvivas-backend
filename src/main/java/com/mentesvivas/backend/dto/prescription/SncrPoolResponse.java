package com.mentesvivas.backend.dto.prescription;

import com.mentesvivas.backend.entity.prescription.PrescriptionType;

public record SncrPoolResponse(PrescriptionType type, String receiptType, int received, long available) {
}
