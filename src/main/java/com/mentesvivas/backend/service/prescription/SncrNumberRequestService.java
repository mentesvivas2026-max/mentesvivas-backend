package com.mentesvivas.backend.service.prescription;

import com.mentesvivas.backend.config.SncrProperties;
import com.mentesvivas.backend.dto.prescription.SncrNumbersRequest;
import com.mentesvivas.backend.dto.prescription.SncrPoolResponse;
import com.mentesvivas.backend.entity.audit.AuditEventType;
import com.mentesvivas.backend.entity.audit.AuditRecord;
import com.mentesvivas.backend.entity.prescription.PrescriptionType;
import com.mentesvivas.backend.entity.prescription.SncrNumber;
import com.mentesvivas.backend.entity.user.User;
import com.mentesvivas.backend.exception.common.ConflictException;
import com.mentesvivas.backend.exception.common.ServiceUnavailableException;
import com.mentesvivas.backend.exception.patient.ImpossibleValueException;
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
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.sncr.mode", havingValue = "ANVISA")
public class SncrNumberRequestService {

    private static final String COUNCIL = "CRM";
    private static final int MIN_NOTIFICATION = 10;
    private static final int MAX_NOTIFICATION = 50;

    private final DoctorPatientAccess doctorAccess;
    private final SncrGateway gateway;
    private final SncrNumberRepository repository;
    private final SncrReceiptCodes codes;
    private final SncrProperties properties;
    private final AuditTrail auditTrail;
    private final Clock clock;

    @Transactional
    public SncrPoolResponse request(SncrNumbersRequest request) {
        User doctor = doctorAccess.requireDoctor();
        PrescriptionType type = requireSpecialType(request.typeOrDefault());
        PrescriberRegistration prescriber = prescriberOf(doctor);
        List<String> numbers = type == PrescriptionType.SPECIAL_CONTROL_B
                ? notificationNumbers(request, prescriber, type)
                : whiteNumbers(request, prescriber, type);
        List<SncrNumber> fresh = freshOnly(doctor, type, numbers);
        repository.saveAll(fresh);
        auditTrail.record(AuditRecord.of(AuditEventType.SNCR_NUMBERS_REQUESTED, doctor.getId())
                .withValues(null, type + ":" + fresh.size()));
        return poolOf(doctor, type, fresh.size());
    }

    @Transactional(readOnly = true)
    public SncrPoolResponse pool(PrescriptionType type) {
        PrescriptionType requested = requireSpecialType(type == null ? PrescriptionType.SPECIAL_CONTROL_B : type);
        return poolOf(doctorAccess.requireDoctor(), requested, 0);
    }

    private List<String> notificationNumbers(SncrNumbersRequest request, PrescriberRegistration prescriber,
                                             PrescriptionType type) {
        Integer quantity = request.quantity();
        if (quantity == null || quantity < MIN_NOTIFICATION || quantity > MAX_NOTIFICATION) {
            throw new ImpossibleValueException("A quantidade deve ficar entre 10 e 50 numeros.");
        }
        return gateway.requestNotificationNumbers(request.accessToken(), prescriber, codes.codeFor(type), quantity);
    }

    private List<String> whiteNumbers(SncrNumbersRequest request, PrescriberRegistration prescriber,
                                      PrescriptionType type) {
        if (properties.platformCnpj() == null || properties.platformCnpj().isBlank()) {
            throw new ServiceUnavailableException("O CNPJ da plataforma nao esta configurado (SNCR_PLATFORM_CNPJ).",
                    null);
        }
        NumberRange range = gateway.requestWhiteRange(request.accessToken(), prescriber, codes.codeFor(type),
                properties.platformCnpj());
        return SncrRangeExpander.expand(range);
    }

    private List<SncrNumber> freshOnly(User doctor, PrescriptionType type, List<String> numbers) {
        Set<String> known = repository.findAllByNumberIn(numbers).stream().map(SncrNumber::getNumber)
                .collect(Collectors.toSet());
        Instant now = clock.instant();
        return numbers.stream().filter(number -> !known.contains(number))
                .map(number -> new SncrNumber(doctor.getId(), codes.codeFor(type), number, now)).toList();
    }

    private PrescriberRegistration prescriberOf(User doctor) {
        if (doctor.getCrm() == null || doctor.getCrmState() == null) {
            throw new ConflictException("O cadastro do medico nao tem CRM e UF para solicitar a numeracao.");
        }
        return new PrescriberRegistration(COUNCIL, doctor.getCrmState(), doctor.getCrm());
    }

    private PrescriptionType requireSpecialType(PrescriptionType type) {
        if (!type.isSpecialControl()) {
            throw new ImpossibleValueException("Informe um tipo de controle especial.");
        }
        return type;
    }

    private SncrPoolResponse poolOf(User doctor, PrescriptionType type, int received) {
        String code = codes.codeFor(type);
        return new SncrPoolResponse(type, code, received,
                repository.countByDoctorIdAndReceiptTypeAndPrescriptionIdIsNull(doctor.getId(), code));
    }
}
