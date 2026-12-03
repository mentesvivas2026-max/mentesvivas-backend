ALTER TABLE prescriptions ADD COLUMN prescription_type VARCHAR(20) NOT NULL DEFAULT 'COMMON';
ALTER TABLE prescriptions ADD COLUMN sncr_number VARCHAR(40);
ALTER TABLE prescriptions ADD CONSTRAINT uq_prescriptions_sncr_number UNIQUE (sncr_number);
