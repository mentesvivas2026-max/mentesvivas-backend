package com.mentesvivas.backend.service.prescription;

import com.mentesvivas.backend.entity.prescription.Prescription;
import com.mentesvivas.backend.entity.user.User;
import com.mentesvivas.backend.exception.common.ServiceUnavailableException;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SncrNumberingTest {

    private final User doctor = new User();

    private Prescription prescription() {
        Prescription prescription = new Prescription();
        prescription.setId(UUID.randomUUID());
        return prescription;
    }

    @Test
    void simulatedNumberIsMarkedAsSimulatedAndStableForTheSamePrescription() {
        SimulatedSncrNumbering numbering = new SimulatedSncrNumbering();
        Prescription prescription = prescription();

        String first = numbering.issue(prescription, doctor);

        assertThat(first).startsWith("SIMULADO-").hasSize("SIMULADO-".length() + 12);
        assertThat(numbering.issue(prescription, doctor)).isEqualTo(first);
    }

    @Test
    void simulatedNumberDiffersBetweenPrescriptions() {
        SimulatedSncrNumbering numbering = new SimulatedSncrNumbering();

        assertThat(numbering.issue(prescription(), doctor)).isNotEqualTo(numbering.issue(prescription(), doctor));
    }

    @Test
    void unavailableNumberingNeverInventsANumber() {
        assertThatThrownBy(() -> new UnavailableSncrNumbering().issue(prescription(), doctor))
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessageContaining("SNCR")
                .hasMessageContaining("nao esta disponivel");
    }
}
