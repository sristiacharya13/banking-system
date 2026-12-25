CREATE TABLE beneficiary (
    id                    BIGINT AUTO_INCREMENT PRIMARY KEY,
    account_id            BIGINT NOT NULL,
    name                  VARCHAR(100) NOT NULL,
    account_number        VARCHAR(30) NOT NULL,
    bank_name             VARCHAR(100) NULL,
    nickname              VARCHAR(100) NULL,
    status                VARCHAR(20) NOT NULL,
    verified_at           TIMESTAMP NULL,
    verified_by_id        BIGINT NULL,
    waiting_period_ends_at TIMESTAMP NULL,
    created_at            TIMESTAMP NOT NULL,
    updated_at            TIMESTAMP NOT NULL,
    CONSTRAINT fk_beneficiary_account FOREIGN KEY (account_id) REFERENCES account(id),
    CONSTRAINT fk_beneficiary_verified_by FOREIGN KEY (verified_by_id) REFERENCES app_user(id),
    KEY idx_beneficiary_account (account_id),
    KEY idx_beneficiary_status (status),
    CONSTRAINT ck_beneficiary_status CHECK (status in ('PENDING','APPROVED','REJECTED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
