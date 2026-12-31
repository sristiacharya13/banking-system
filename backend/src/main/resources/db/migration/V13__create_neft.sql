CREATE TABLE neft_transfer (
    reference      VARCHAR(30)  PRIMARY KEY,
    beneficiary_id BIGINT       NOT NULL,
    payee_name     VARCHAR(100) NOT NULL,
    payee_account  VARCHAR(30)  NOT NULL,
    payee_ifsc     VARCHAR(11)  NULL,
    failure_reason VARCHAR(255) NULL,
    processed_at   DATETIME(6)  NULL,
    CONSTRAINT fk_neft_transfer FOREIGN KEY (reference) REFERENCES transfer(reference)
);

CREATE TABLE transfer_otp (
    user_id    BIGINT       PRIMARY KEY,
    purpose    VARCHAR(100) NOT NULL,
    otp_hash   VARCHAR(100) NOT NULL,
    expires_at DATETIME     NOT NULL,
    attempts   INT          NOT NULL DEFAULT 0
);