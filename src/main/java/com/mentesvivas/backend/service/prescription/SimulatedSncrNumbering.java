package com.mentesvivas.backend.service.prescription;

import com.mentesvivas.backend.entity.prescription.Prescription;
import com.mentesvivas.backend.entity.user.User;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
@ConditionalOnProperty(name = "app.sncr.mode", havingValue = "SIMULATED")
public class SimulatedSncrNumbering implements SncrNumbering {

    private static final String PREFIX = "SIMULADO-";
    private static final int DIGITS = 12;

    @Override
    public String issue(Prescription prescription, User doctor) {
        String compact = prescription.getId().toString().replace("-", "");
        return PREFIX + compact.substring(0, DIGITS).toUpperCase(Locale.ROOT);
    }
}
