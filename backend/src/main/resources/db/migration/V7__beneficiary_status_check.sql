ALTER TABLE beneficiary DROP CHECK ck_beneficiary_status;

ALTER TABLE beneficiary ADD CONSTRAINT ck_beneficiary_status
    CHECK (status IN ('PENDING', 'VERIFICATION_FAILED', 'VERIFIED', 'APPROVED', 'REJECTED'));