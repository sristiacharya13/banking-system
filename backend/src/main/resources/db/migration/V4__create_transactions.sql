CREATE TABLE transaction_record (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    transaction_number  VARCHAR(30) NOT NULL UNIQUE,
    account_id          BIGINT NOT NULL,
    type                VARCHAR(20) NOT NULL,
    amount              DECIMAL(19,2) NOT NULL,
    balance_after       DECIMAL(19,2) NOT NULL,
    description         VARCHAR(500) DEFAULT NULL,
    created_at          TIMESTAMP NOT NULL,
    created_by_id       BIGINT NULL,
    idempotency_key     VARCHAR(100) NULL UNIQUE,
    CONSTRAINT fk_tx_account FOREIGN KEY (account_id) REFERENCES account(id),
    CONSTRAINT fk_tx_created_by FOREIGN KEY (created_by_id) REFERENCES app_user(id),
    KEY idx_tx_account (account_id),
    KEY idx_tx_created_at (created_at),
    KEY idx_tx_type (type)
);
