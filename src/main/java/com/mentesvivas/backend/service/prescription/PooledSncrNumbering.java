package com.mentesvivas.backend.service.prescription;

import com.mentesvivas.backend.entity.prescription.Prescription;
import com.mentesvivas.backend.entity.prescription.SncrNumber;
import com.mentesvivas.backend.entity.user.User;
import com.mentesvivas.backend.exception.common.ConflictException;
import com.mentesvivas.backend.repository.prescription.SncrNumberRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.Optional;

@Component
@ConditionalOnProperty(name = "app.sncr.mode", havingValue = "ANVISA")
public class PooledSncrNumbering implements SncrNumbering {

    private final SncrNumberRepository repository;
    private final SncrReceiptCodes codes;
    private final Clock clock;

    public PooledSncrNumbering(SncrNumberRepository repository, SncrReceiptCodes codes, Clock clock) {
        this.repository = repository;
        this.codes = codes;
        this.clock = clock;
    }

    @Override
    public String issue(Prescription prescription, User doctor) {
        Optional<SncrNumber> already = repository.findByPrescriptionId(prescription.getId());
        if (already.isPresent()) {
            return already.get().getNumber();
        }
        SncrNumber next = repository
                .findFirstByDoctorIdAndReceiptTypeAndPrescriptionIdIsNullOrderByCreatedAtAscNumberAsc(
                        doctor.getId(), codes.codeFor(prescription.getType()))
                .orElseThrow(() -> new ConflictException("Voce nao tem numeracao disponivel para este tipo de "
                        + "receita. Solicite numeracao no SNCR e tente assinar de novo."));
        next.assignTo(prescription.getId(), clock.instant());
        return repository.save(next).getNumber();
    }
}
