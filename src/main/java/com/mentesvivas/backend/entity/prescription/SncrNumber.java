package com.mentesvivas.backend.entity.prescription;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "sncr_numbers")
@Getter
@NoArgsConstructor
public class SncrNumber {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID doctorId;

    @Column(nullable = false, length = 10)
    private String receiptType;

    @Column(nullable = false, length = 40)
    private String number;

    private UUID prescriptionId;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant assignedAt;

    public SncrNumber(UUID doctorId, String receiptType, String number, Instant createdAt) {
        this.doctorId = doctorId;
        this.receiptType = receiptType;
        this.number = number;
        this.createdAt = createdAt;
    }

    public void assignTo(UUID prescriptionId, Instant at) {
        this.prescriptionId = prescriptionId;
        this.assignedAt = at;
    }
}
