package com.mentesvivas.backend.service.prescription;

import com.mentesvivas.backend.config.SncrProperties;
import com.mentesvivas.backend.entity.prescription.Prescription;
import com.mentesvivas.backend.entity.prescription.SncrNumber;
import com.mentesvivas.backend.entity.user.User;
import com.mentesvivas.backend.exception.common.ConflictException;
import com.mentesvivas.backend.exception.common.ServiceUnavailableException;
import com.mentesvivas.backend.repository.prescription.SncrNumberRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PooledSncrNumberingTest {

    private static final Instant NOW = Instant.parse("2026-12-02T12:00:00Z");

    private SncrGateway gateway;
    private SncrNumberRepository repository;
    private PooledSncrNumbering numbering;
    private User doctor;
    private Prescription prescription;

    @BeforeEach
    void setUp() {
        gateway = mock(SncrGateway.class);
        repository = mock(SncrNumberRepository.class);
        numbering = new PooledSncrNumbering(gateway, repository, properties(50), Clock.fixed(NOW, ZoneOffset.UTC));
        doctor = mock(User.class);
        when(doctor.getId()).thenReturn(UUID.randomUUID());
        when(doctor.getCrm()).thenReturn("654321");
        when(doctor.getCrmState()).thenReturn("SP");
        prescription = new Prescription();
        prescription.setId(UUID.randomUUID());
        when(repository.save(any(SncrNumber.class))).thenAnswer(call -> call.getArgument(0));
    }

    private static SncrProperties properties(int batch) {
        return new SncrProperties(SncrProperties.Mode.ANVISA, "https://sncr.test", "https://auth.test", "id",
                "secret", "NRB", batch, Duration.ofSeconds(5));
    }

    private void poolHas(SncrNumber... numbers) {
        when(repository.findFirstByDoctorIdAndReceiptTypeAndPrescriptionIdIsNullOrderByCreatedAtAscNumberAsc(
                doctor.getId(), "NRB")).thenReturn(Optional.of(numbers[0]));
    }

    private SncrNumber free(String number) {
        return new SncrNumber(doctor.getId(), "NRB", number, NOW);
    }

    @Test
    void usesTheNextFreeNumberWithoutCallingTheProvider() {
        poolHas(free("2411.1-00.0000001"));

        assertThat(numbering.issue(prescription, doctor)).isEqualTo("2411.1-00.0000001");
        verify(gateway, never()).requestNotificationNumbers(any(), any(), anyInt());
    }

    @Test
    void marksTheNumberAsAssignedToThePrescription() {
        SncrNumber number = free("2411.1-00.0000001");
        poolHas(number);

        numbering.issue(prescription, doctor);

        assertThat(number.getPrescriptionId()).isEqualTo(prescription.getId());
        assertThat(number.getAssignedAt()).isEqualTo(NOW);
    }

    @Test
    void returnsTheNumberAlreadyAssignedToTheSamePrescription() {
        SncrNumber taken = free("2411.1-00.0000009");
        taken.assignTo(prescription.getId(), NOW);
        when(repository.findByPrescriptionId(prescription.getId())).thenReturn(Optional.of(taken));

        assertThat(numbering.issue(prescription, doctor)).isEqualTo("2411.1-00.0000009");
        verify(gateway, never()).requestNotificationNumbers(any(), any(), anyInt());
    }

    @Test
    void requestsABatchWhenThePoolIsEmptyAndStoresIt() {
        SncrNumber first = free("2411.1-00.0000001");
        when(repository.findFirstByDoctorIdAndReceiptTypeAndPrescriptionIdIsNullOrderByCreatedAtAscNumberAsc(
                doctor.getId(), "NRB")).thenReturn(Optional.empty(), Optional.of(first));
        when(gateway.requestNotificationNumbers(new PrescriberRegistration("CRM", "SP", "654321"), "NRB", 50))
                .thenReturn(List.of("2411.1-00.0000001", "2411.1-00.0000002"));

        assertThat(numbering.issue(prescription, doctor)).isEqualTo("2411.1-00.0000001");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Iterable<SncrNumber>> stored = ArgumentCaptor.forClass(Iterable.class);
        verify(repository).saveAll(stored.capture());
        assertThat(stored.getValue()).extracting(SncrNumber::getNumber)
                .containsExactly("2411.1-00.0000001", "2411.1-00.0000002");
    }

    @Test
    void noAuthorizedNumberingIsAConflict() {
        when(repository.findFirstByDoctorIdAndReceiptTypeAndPrescriptionIdIsNullOrderByCreatedAtAscNumberAsc(
                any(), eq("NRB"))).thenReturn(Optional.empty());
        when(gateway.requestNotificationNumbers(any(), any(), anyInt())).thenReturn(List.of());

        assertThatThrownBy(() -> numbering.issue(prescription, doctor)).isInstanceOf(ConflictException.class)
                .hasMessageContaining("Vigilancia Sanitaria");
        verify(repository, never()).save(any());
    }

    @Test
    void providerOutageKeepsTheServiceUnavailableSignal() {
        when(repository.findFirstByDoctorIdAndReceiptTypeAndPrescriptionIdIsNullOrderByCreatedAtAscNumberAsc(
                any(), eq("NRB"))).thenReturn(Optional.empty());
        when(gateway.requestNotificationNumbers(any(), any(), anyInt()))
                .thenThrow(new ServiceUnavailableException("SNCR fora do ar", null));

        assertThatThrownBy(() -> numbering.issue(prescription, doctor))
                .isInstanceOf(ServiceUnavailableException.class);
    }

    @Test
    void doctorWithoutCrmCannotRequestNumbers() {
        when(doctor.getCrm()).thenReturn(null);
        when(repository.findFirstByDoctorIdAndReceiptTypeAndPrescriptionIdIsNullOrderByCreatedAtAscNumberAsc(
                any(), eq("NRB"))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> numbering.issue(prescription, doctor)).isInstanceOf(ConflictException.class);
        verify(gateway, never()).requestNotificationNumbers(any(), any(), anyInt());
    }

    @Test
    void batchSizeOutsideTheProviderRangeFailsAtStartup() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

        assertThatThrownBy(() -> new PooledSncrNumbering(gateway, repository, properties(9), clock))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new PooledSncrNumbering(gateway, repository, properties(51), clock))
                .isInstanceOf(IllegalStateException.class);
    }
}
