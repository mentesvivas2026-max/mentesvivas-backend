package com.mentesvivas.backend.entity.prescription;

public enum PrescriptionType {
    COMMON,
    SPECIAL_CONTROL_B;

    public boolean isSpecialControl() {
        return this == SPECIAL_CONTROL_B;
    }
}
