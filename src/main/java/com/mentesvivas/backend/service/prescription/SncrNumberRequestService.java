package com.mentesvivas.backend.service.prescription;

import com.mentesvivas.backend.config.SncrProperties;
import com.mentesvivas.backend.dto.prescription.SncrNumbersRequest;
import com.mentesvivas.backend.dto.prescription.SncrPoolResponse;
import com.mentesvivas.backend.entity.audit.AuditEventType;
import com.mentesvivas.backend.entity.audit.AuditRecord;
import com.mentesvivas.backend.entity.prescription.SncrNumber;
import com.mentesvivas.backend.entity.user.User;
import com.mentesvivas.backend.exception.common.ConflictException;
import com.mentesvivas.backend.repository.prescription.SncrNumberRepository;
import com.mentesvivas.backend.service.audit.AuditTrail;
import com.mentesvivas.backend.service.clinical.DoctorPatientAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.sncr.mode", havingValue = "ANVISA")
public class SncrNumberRequestService {

    private static final String COUNCIL = "CRM";

    private final DoctorPatientAccess doctorAccess;
    private final SncrGateway gateway;
    private final SncrNumberRepository repository;
    private final SncrProperties properties;
    private final AuditTrail auditTrail;
    private final Clock clock;

    @Transactional
    public SncrPoolResponse request(SncrNumbersRequest request) {
        User doctor = doctorAccess.requireDoctor();
        if (doctor.getCrm() == null || doctor.getCrmState() == null) {
            throw new ConflictException("O cadastro do medico nao tem CRM e UF para solicitar a numeracao.");
        }
        PrescriberRegistration prescriber = new PrescriberRegistration(COUNCIL, doctor.getCrmState(), doctor.getCrm());
        List<String> numbers = gateway.requestNotificationNumbers(request.accessToken(), prescriber,
                properties.receiptType(), request.quantity());
        Instant now = clock.instant();
        List<SncrNumber> fresh = numbers.stream().filter(number -> !repository.existsByNumber(number))
                .map(number -> new SncrNumber(doctor.getId(), properties.receiptType(), number, now)).toList();
        repository.saveAll(fresh);
        auditTrail.record(AuditRecord.of(AuditEventType.SNCR_NUMBERS_REQUESTED, doctor.getId())
                .withValues(null, String.valueOf(fresh.size())));
        return poolOf(doctor, fresh.size());
    }

    @Transactional(readOnly = true)
    public SncrPoolResponse pool() {
        return poolOf(doctorAccess.requireDoctor(), 0);
    }

    private SncrPoolResponse poolOf(User doctor, int received) {
        return new SncrPoolResponse(properties.receiptType(), received,
                repository.countByDoctorIdAndReceiptTypeAndPrescriptionIdIsNull(doctor.getId(),
                        properties.receiptType()));
    }
}
