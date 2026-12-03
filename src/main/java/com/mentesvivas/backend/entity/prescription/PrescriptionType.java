package com.mentesvivas.backend.entity.prescription;

public enum PrescriptionType {
    COMMON,
    SPECIAL_CONTROL_B,
    SPECIAL_WHITE,
    RETENTION_WHITE;

    public boolean isSpecialControl() {
        return this != COMMON;
    }
}
