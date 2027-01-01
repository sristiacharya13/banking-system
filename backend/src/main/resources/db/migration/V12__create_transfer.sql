CREATE TABLE transfer (
    reference        VARCHAR(30) PRIMARY KEY,
    type             VARCHAR(10)   NOT NULL,
    from_account_id  BIGINT        NOT NULL,
    to_account_id    BIGINT        NULL,
    amount           DECIMAL(19,2) NOT NULL,
    status           VARCHAR(20)   NOT NULL,
    initiated_by     BIGINT        NOT NULL,
    idempotency_key  VARCHAR(100)  NOT NULL,
    created_at       DATETIME(6)   NOT NULL,
    UNIQUE KEY uk_transfer_key (initiated_by, idempotency_key),
    CONSTRAINT fk_transfer_from FOREIGN KEY (from_account_id) REFERENCES account(id),
    CONSTRAINT fk_transfer_to FOREIGN KEY (to_account_id) REFERENCES account(id)
);

CREATE TABLE ledger_entry (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    transfer_ref VARCHAR(30)   NOT NULL,
    account_id   BIGINT        NULL,
    gl_code      VARCHAR(30)   NULL,
    direction    VARCHAR(6)    NOT NULL,
    amount       DECIMAL(19,2) NOT NULL,
    created_at   DATETIME(6)   NOT NULL,
    CONSTRAINT fk_ledger_transfer FOREIGN KEY (transfer_ref) REFERENCES transfer(reference),
    CONSTRAINT fk_ledger_account FOREIGN KEY (account_id) REFERENCES account(id)
);