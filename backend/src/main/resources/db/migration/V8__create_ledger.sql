CREATE TABLE journal (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    reference      VARCHAR(36)   NOT NULL UNIQUE,
    request_key    VARCHAR(64)   NOT NULL UNIQUE,
    beneficiary_id BIGINT,
    amount         DECIMAL(19,2) NOT NULL,
    narration      VARCHAR(255)  NOT NULL,
    created_by     VARCHAR(255)  NOT NULL,
    created_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE ledger_entry (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    journal_id BIGINT        NOT NULL,
    account_id BIGINT,
    gl_code    VARCHAR(20),
    direction  VARCHAR(6)    NOT NULL,
    amount     DECIMAL(19,2) NOT NULL,
    FOREIGN KEY (journal_id) REFERENCES journal(id),
    CHECK (direction IN ('DEBIT', 'CREDIT')),
    CHECK (amount > 0),
    CHECK ((account_id IS NULL) <> (gl_code IS NULL))
);