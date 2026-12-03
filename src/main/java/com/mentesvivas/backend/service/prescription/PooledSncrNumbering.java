package com.mentesvivas.backend.service.prescription;

import com.mentesvivas.backend.config.SncrProperties;
import com.mentesvivas.backend.entity.prescription.Prescription;
import com.mentesvivas.backend.entity.prescription.SncrNumber;
import com.mentesvivas.backend.entity.user.User;
import com.mentesvivas.backend.exception.common.ConflictException;
import com.mentesvivas.backend.repository.prescription.SncrNumberRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Component
@ConditionalOnProperty(name = "app.sncr.mode", havingValue = "ANVISA")
public class PooledSncrNumbering implements SncrNumbering {

    private static final String COUNCIL = "CRM";
    private static final int MIN_BATCH = 10;
    private static final int MAX_BATCH = 50;

    private final SncrGateway gateway;
    private final SncrNumberRepository repository;
    private final SncrProperties properties;
    private final Clock clock;

    public PooledSncrNumbering(SncrGateway gateway, SncrNumberRepository repository, SncrProperties properties,
                               Clock clock) {
        if (properties.batchSize() < MIN_BATCH || properties.batchSize() > MAX_BATCH) {
            throw new IllegalStateException("app.sncr.batch-size deve ficar entre 10 e 50.");
        }
        this.gateway = gateway;
        this.repository = repository;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public String issue(Prescription prescription, User doctor) {
        Optional<SncrNumber> already = repository.findByPrescriptionId(prescription.getId());
        if (already.isPresent()) {
            return already.get().getNumber();
        }
        SncrNumber next = nextFree(doctor).or(() -> replenish(doctor).flatMap(count -> nextFree(doctor)))
                .orElseThrow(() -> new ConflictException("Nao ha numeracao de notificacao de receita autorizada "
                        + "pela Vigilancia Sanitaria para este medico. Solicite a numeracao e tente novamente."));
        next.assignTo(prescription.getId(), clock.instant());
        return repository.save(next).getNumber();
    }

    private Optional<SncrNumber> nextFree(User doctor) {
        return repository.findFirstByDoctorIdAndReceiptTypeAndPrescriptionIdIsNullOrderByCreatedAtAscNumberAsc(
                doctor.getId(), properties.receiptType());
    }

    private Optional<Integer> replenish(User doctor) {
        if (doctor.getCrm() == null || doctor.getCrmState() == null) {
            throw new ConflictException("O cadastro do medico nao tem CRM e UF para solicitar a numeracao.");
        }
        PrescriberRegistration prescriber = new PrescriberRegistration(COUNCIL, doctor.getCrmState(), doctor.getCrm());
        List<String> numbers = gateway.requestNotificationNumbers(prescriber, properties.receiptType(),
                properties.batchSize());
        Instant now = clock.instant();
        repository.saveAll(numbers.stream()
                .map(number -> new SncrNumber(doctor.getId(), properties.receiptType(), number, now)).toList());
        return numbers.isEmpty() ? Optional.empty() : Optional.of(numbers.size());
    }
}
