package com.mentesvivas.backend.service.prescription;

import com.mentesvivas.backend.config.SncrProperties;
import com.mentesvivas.backend.entity.prescription.PrescriptionType;
import org.springframework.stereotype.Component;

@Component
public class SncrReceiptCodes {

    private final SncrProperties properties;

    public SncrReceiptCodes(SncrProperties properties) {
        this.properties = properties;
    }

    public String codeFor(PrescriptionType type) {
        return switch (type) {
            case SPECIAL_CONTROL_B -> properties.receiptType();
            case SPECIAL_WHITE -> "RCE";
            case RETENTION_WHITE -> "RET";
            case COMMON -> throw new IllegalArgumentException("A receita comum nao usa numeracao do SNCR.");
        };
    }
}
