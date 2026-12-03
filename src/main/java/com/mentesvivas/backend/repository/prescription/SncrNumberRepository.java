package com.mentesvivas.backend.repository.prescription;

import com.mentesvivas.backend.entity.prescription.SncrNumber;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;
import java.util.UUID;

public interface SncrNumberRepository extends JpaRepository<SncrNumber, UUID> {

    Optional<SncrNumber> findByPrescriptionId(UUID prescriptionId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<SncrNumber> findFirstByDoctorIdAndReceiptTypeAndPrescriptionIdIsNullOrderByCreatedAtAscNumberAsc(
            UUID doctorId, String receiptType);

    boolean existsByNumber(String number);

    long countByDoctorIdAndReceiptTypeAndPrescriptionIdIsNull(UUID doctorId, String receiptType);
}
