package com.mentesvivas.backend.service.prescription;

import com.mentesvivas.backend.config.SncrProperties;
import com.mentesvivas.backend.dto.prescription.SncrNumbersRequest;
import com.mentesvivas.backend.dto.prescription.SncrPoolResponse;
import com.mentesvivas.backend.entity.prescription.PrescriptionType;
import com.mentesvivas.backend.entity.prescription.SncrNumber;
import com.mentesvivas.backend.entity.user.User;
import com.mentesvivas.backend.exception.common.ConflictException;
import com.mentesvivas.backend.exception.common.ServiceUnavailableException;
import com.mentesvivas.backend.exception.patient.ImpossibleValueException;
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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SncrNumberRequestServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-02T12:00:00Z");
    private static final PrescriberRegistration DOCTOR = new PrescriberRegistration("CRM", "SP", "654321");

    private DoctorPatientAccess access;
    private SncrGateway gateway;
    private SncrNumberRepository repository;
    private AuditTrail auditTrail;
    private User doctor;

    @BeforeEach
    void setUp() {
        access = mock(DoctorPatientAccess.class);
        gateway = mock(SncrGateway.class);
        repository = mock(SncrNumberRepository.class);
        auditTrail = mock(AuditTrail.class);
        doctor = mock(User.class);
        when(doctor.getId()).thenReturn(UUID.randomUUID());
        when(doctor.getCrm()).thenReturn("654321");
        when(doctor.getCrmState()).thenReturn("SP");
        when(access.requireDoctor()).thenReturn(doctor);
    }

    private SncrNumberRequestService service(String platformCnpj) {
        SncrProperties properties = new SncrProperties(SncrProperties.Mode.ANVISA, "https://sncr.test", "NRB",
                platformCnpj, Duration.ofSeconds(5));
        return new SncrNumberRequestService(access, gateway, repository, new SncrReceiptCodes(properties),
                properties, auditTrail, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @SuppressWarnings("unchecked")
    private List<SncrNumber> stored() {
        ArgumentCaptor<Iterable<SncrNumber>> captor = ArgumentCaptor.forClass(Iterable.class);
        verify(repository).saveAll(captor.capture());
        return (List<SncrNumber>) captor.getValue();
    }

    @Test
    void storesTheNotificationNumbersUsingTheDoctorTokenAndRegistration() {
        when(gateway.requestNotificationNumbers("token", DOCTOR, "NRB", 10))
                .thenReturn(List.of("2411.1-00.0000001", "2411.1-00.0000002"));
        when(repository.countByDoctorIdAndReceiptTypeAndPrescriptionIdIsNull(doctor.getId(), "NRB")).thenReturn(2L);

        SncrPoolResponse response = service("").request(new SncrNumbersRequest("token", null, 10));

        assertThat(response).isEqualTo(new SncrPoolResponse(PrescriptionType.SPECIAL_CONTROL_B, "NRB", 2, 2));
        assertThat(stored()).extracting(SncrNumber::getNumber).containsExactly("2411.1-00.0000001",
                "2411.1-00.0000002");
        verify(auditTrail).record(any());
    }

    @Test
    void notificationQuantityOutsideTheProviderRangeIsRejected() {
        SncrNumberRequestService service = service("");

        assertThatThrownBy(() -> service.request(new SncrNumbersRequest("token", null, 9)))
                .isInstanceOf(ImpossibleValueException.class);
        assertThatThrownBy(() -> service.request(new SncrNumbersRequest("token", null, 51)))
                .isInstanceOf(ImpossibleValueException.class);
        assertThatThrownBy(() -> service.request(new SncrNumbersRequest("token", null, null)))
                .isInstanceOf(ImpossibleValueException.class);
        verify(gateway, never()).requestNotificationNumbers(any(), any(), any(), anyInt());
    }

    @Test
    void whiteRangeIsExpandedAndStoredUnderItsOwnReceiptType() {
        when(gateway.requestWhiteRange("token", DOCTOR, "RCE", "11111111111111"))
                .thenReturn(new NumberRange("2602.6-53.0000001", "2602.6-53.0001000", 1000));
        when(repository.countByDoctorIdAndReceiptTypeAndPrescriptionIdIsNull(doctor.getId(), "RCE"))
                .thenReturn(1000L);

        SncrPoolResponse response = service("11111111111111")
                .request(new SncrNumbersRequest("token", PrescriptionType.SPECIAL_WHITE, null));

        assertThat(response).isEqualTo(new SncrPoolResponse(PrescriptionType.SPECIAL_WHITE, "RCE", 1000, 1000));
        assertThat(stored()).hasSize(1000).allMatch(number -> "RCE".equals(number.getReceiptType()));
    }

    @Test
    void retentionUsesItsOwnReceiptCode() {
        when(gateway.requestWhiteRange(anyString(), any(), anyString(), anyString()))
                .thenReturn(new NumberRange("2602.6-53.0000001", "2602.6-53.0000003", 3));

        service("11111111111111").request(new SncrNumbersRequest("token", PrescriptionType.RETENTION_WHITE, null));

        verify(gateway).requestWhiteRange("token", DOCTOR, "RET", "11111111111111");
        assertThat(stored()).allMatch(number -> "RET".equals(number.getReceiptType()));
    }

    @Test
    void whiteRequestWithoutThePlatformCnpjIsServiceUnavailableAndNeverCallsTheProvider() {
        SncrNumberRequestService service = service("");

        assertThatThrownBy(() -> service.request(new SncrNumbersRequest("token", PrescriptionType.SPECIAL_WHITE,
                null))).isInstanceOf(ServiceUnavailableException.class).hasMessageContaining("SNCR_PLATFORM_CNPJ");
        verify(gateway, never()).requestWhiteRange(any(), any(), any(), any());
    }

    @Test
    void numbersAlreadyStoredAreNotInsertedAgain() {
        when(gateway.requestNotificationNumbers(any(), any(), any(), anyInt()))
                .thenReturn(List.of("2411.1-00.0000001", "2411.1-00.0000002"));
        SncrNumber known = new SncrNumber(doctor.getId(), "NRB", "2411.1-00.0000001", NOW);
        when(repository.findAllByNumberIn(any())).thenReturn(List.of(known));

        SncrPoolResponse response = service("").request(new SncrNumbersRequest("token", null, 10));

        assertThat(response.received()).isEqualTo(1);
    }

    @Test
    void commonPrescriptionTypeIsRejected() {
        SncrNumberRequestService service = service("");

        assertThatThrownBy(() -> service.request(new SncrNumbersRequest("token", PrescriptionType.COMMON, 10)))
                .isInstanceOf(ImpossibleValueException.class);
        assertThatThrownBy(() -> service.pool(PrescriptionType.COMMON)).isInstanceOf(ImpossibleValueException.class);
    }

    @Test
    void doctorWithoutCrmCannotRequestNumbers() {
        when(doctor.getCrm()).thenReturn(null);
        SncrNumberRequestService service = service("");

        assertThatThrownBy(() -> service.request(new SncrNumbersRequest("token", null, 10)))
                .isInstanceOf(ConflictException.class);
        verify(gateway, never()).requestNotificationNumbers(any(), any(), any(), anyInt());
    }

    @Test
    void poolStatusDefaultsToNotificationBAndReportsTheFreeNumbers() {
        when(repository.countByDoctorIdAndReceiptTypeAndPrescriptionIdIsNull(doctor.getId(), "NRB")).thenReturn(7L);

        assertThat(service("").pool(null))
                .isEqualTo(new SncrPoolResponse(PrescriptionType.SPECIAL_CONTROL_B, "NRB", 0, 7));
    }
}
