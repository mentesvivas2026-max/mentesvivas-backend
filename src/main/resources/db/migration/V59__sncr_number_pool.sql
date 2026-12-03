CREATE TABLE sncr_numbers (
    id UUID PRIMARY KEY,
    doctor_id UUID NOT NULL,
    receipt_type VARCHAR(10) NOT NULL,
    number VARCHAR(40) NOT NULL,
    prescription_id UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    assigned_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT uq_sncr_numbers_number UNIQUE (number),
    CONSTRAINT uq_sncr_numbers_prescription UNIQUE (prescription_id)
);

CREATE INDEX idx_sncr_numbers_doctor_free ON sncr_numbers (doctor_id, prescription_id);
