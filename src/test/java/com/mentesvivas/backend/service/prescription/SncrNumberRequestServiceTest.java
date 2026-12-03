package com.mentesvivas.backend.service.prescription;

import com.mentesvivas.backend.config.SncrProperties;
import com.mentesvivas.backend.dto.prescription.SncrNumbersRequest;
import com.mentesvivas.backend.dto.prescription.SncrPoolResponse;
import com.mentesvivas.backend.entity.prescription.SncrNumber;
import com.mentesvivas.backend.entity.user.User;
import com.mentesvivas.backend.exception.common.ConflictException;
import com.mentesvivas.backend.repository.prescription.SncrNumberRepository;
import com.mentesvivas.backend.service.audit.AuditTrail;
import com.mentesvivas.backend.service.clinical.DoctorPatientAccess;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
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

class SncrNumberRequestServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-02T12:00:00Z");

    private DoctorPatientAccess access;
    private SncrGateway gateway;
    private SncrNumberRepository repository;
    private AuditTrail auditTrail;
    private SncrNumberRequestService service;
    private User doctor;

    @BeforeEach
    void setUp() {
        access = mock(DoctorPatientAccess.class);
        gateway = mock(SncrGateway.class);
        repository = mock(SncrNumberRepository.class);
        auditTrail = mock(AuditTrail.class);
        SncrProperties properties = new SncrProperties(SncrProperties.Mode.ANVISA, "https://sncr.test", "NRB",
                Duration.ofSeconds(5));
        service = new SncrNumberRequestService(access, gateway, repository, properties, auditTrail,
                Clock.fixed(NOW, ZoneOffset.UTC));
        doctor = mock(User.class);
        when(doctor.getId()).thenReturn(UUID.randomUUID());
        when(doctor.getCrm()).thenReturn("654321");
        when(doctor.getCrmState()).thenReturn("SP");
        when(access.requireDoctor()).thenReturn(doctor);
    }

    @Test
    void storesTheNumbersReceivedUsingTheDoctorTokenAndRegistration() {
        when(gateway.requestNotificationNumbers("token", new PrescriberRegistration("CRM", "SP", "654321"), "NRB", 10))
                .thenReturn(List.of("2411.1-00.0000001", "2411.1-00.0000002"));
        when(repository.countByDoctorIdAndReceiptTypeAndPrescriptionIdIsNull(doctor.getId(), "NRB")).thenReturn(2L);

        SncrPoolResponse response = service.request(new SncrNumbersRequest("token", 10));

        assertThat(response).isEqualTo(new SncrPoolResponse("NRB", 2, 2));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Iterable<SncrNumber>> stored = ArgumentCaptor.forClass(Iterable.class);
        verify(repository).saveAll(stored.capture());
        assertThat(stored.getValue()).extracting(SncrNumber::getNumber)
                .containsExactly("2411.1-00.0000001", "2411.1-00.0000002");
        verify(auditTrail).record(any());
    }

    @Test
    void numbersAlreadyStoredAreNotInsertedAgain() {
        when(gateway.requestNotificationNumbers(any(), any(), any(), anyInt()))
                .thenReturn(List.of("2411.1-00.0000001", "2411.1-00.0000002"));
        when(repository.existsByNumber("2411.1-00.0000001")).thenReturn(true);

        SncrPoolResponse response = service.request(new SncrNumbersRequest("token", 10));

        assertThat(response.received()).isEqualTo(1);
    }

    @Test
    void doctorWithoutCrmCannotRequestNumbers() {
        when(doctor.getCrm()).thenReturn(null);

        assertThatThrownBy(() -> service.request(new SncrNumbersRequest("token", 10)))
                .isInstanceOf(ConflictException.class);
        verify(gateway, never()).requestNotificationNumbers(any(), any(), eq("NRB"), anyInt());
    }

    @Test
    void poolStatusReportsTheFreeNumbers() {
        when(repository.countByDoctorIdAndReceiptTypeAndPrescriptionIdIsNull(doctor.getId(), "NRB")).thenReturn(7L);

        assertThat(service.pool()).isEqualTo(new SncrPoolResponse("NRB", 0, 7));
    }
}
