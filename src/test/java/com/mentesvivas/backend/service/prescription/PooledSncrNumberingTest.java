package com.mentesvivas.backend.service.prescription;

import com.mentesvivas.backend.config.SncrProperties;
import com.mentesvivas.backend.entity.prescription.Prescription;
import com.mentesvivas.backend.entity.prescription.PrescriptionType;
import com.mentesvivas.backend.entity.prescription.SncrNumber;
import com.mentesvivas.backend.entity.user.User;
import com.mentesvivas.backend.exception.common.ConflictException;
import com.mentesvivas.backend.repository.prescription.SncrNumberRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PooledSncrNumberingTest {

    private static final Instant NOW = Instant.parse("2026-12-02T12:00:00Z");

    private SncrNumberRepository repository;
    private PooledSncrNumbering numbering;
    private User doctor;
    private Prescription prescription;

    @BeforeEach
    void setUp() {
        repository = mock(SncrNumberRepository.class);
        SncrProperties properties = new SncrProperties(SncrProperties.Mode.ANVISA, "https://sncr.test", "NRB", "11111111111111",
                Duration.ofSeconds(5));
        numbering = new PooledSncrNumbering(repository, new SncrReceiptCodes(properties), Clock.fixed(NOW, ZoneOffset.UTC));
        doctor = mock(User.class);
        when(doctor.getId()).thenReturn(UUID.randomUUID());
        prescription = new Prescription();
        prescription.setId(UUID.randomUUID());
        prescription.setType(PrescriptionType.SPECIAL_CONTROL_B);
        when(repository.save(any(SncrNumber.class))).thenAnswer(call -> call.getArgument(0));
    }

    private void poolReturns(Optional<SncrNumber> next) {
        poolReturns("NRB", next);
    }

    private void poolReturns(String code, Optional<SncrNumber> next) {
        when(repository.findFirstByDoctorIdAndReceiptTypeAndPrescriptionIdIsNullOrderByCreatedAtAscNumberAsc(
                doctor.getId(), code)).thenReturn(next);
    }

    private SncrNumber free(String number) {
        return new SncrNumber(doctor.getId(), "NRB", number, NOW);
    }

    @Test
    void usesTheNextFreeNumberAndMarksItAsAssigned() {
        SncrNumber number = free("2411.1-00.0000001");
        poolReturns(Optional.of(number));

        assertThat(numbering.issue(prescription, doctor)).isEqualTo("2411.1-00.0000001");

        assertThat(number.getPrescriptionId()).isEqualTo(prescription.getId());
        assertThat(number.getAssignedAt()).isEqualTo(NOW);
    }

    @Test
    void eachPrescriptionTypeDrawsFromItsOwnPool() {
        prescription.setType(PrescriptionType.SPECIAL_WHITE);
        poolReturns("RCE", Optional.of(free("2602.6-53.0000001")));

        assertThat(numbering.issue(prescription, doctor)).isEqualTo("2602.6-53.0000001");

        Prescription retention = new Prescription();
        retention.setId(UUID.randomUUID());
        retention.setType(PrescriptionType.RETENTION_WHITE);
        poolReturns("RET", Optional.empty());

        assertThatThrownBy(() -> numbering.issue(retention, doctor)).isInstanceOf(ConflictException.class);
    }

    @Test
    void returnsTheNumberAlreadyAssignedToTheSamePrescription() {
        SncrNumber taken = free("2411.1-00.0000009");
        taken.assignTo(prescription.getId(), NOW);
        when(repository.findByPrescriptionId(prescription.getId())).thenReturn(Optional.of(taken));

        assertThat(numbering.issue(prescription, doctor)).isEqualTo("2411.1-00.0000009");
        verify(repository, never()).save(any());
    }

    @Test
    void emptyPoolAsksTheDoctorToRequestNumberingFirst() {
        poolReturns(Optional.empty());

        assertThatThrownBy(() -> numbering.issue(prescription, doctor)).isInstanceOf(ConflictException.class)
                .hasMessageContaining("Solicite numeracao");
        verify(repository, never()).save(any());
    }
}
