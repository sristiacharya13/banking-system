CREATE TABLE ifsc_code (
    ifsc      VARCHAR(11) PRIMARY KEY,
    bank_name VARCHAR(100) NOT NULL
);

CREATE TABLE mock_bank_account (
    ifsc           VARCHAR(11)  NOT NULL,
    account_number VARCHAR(30)  NOT NULL,
    holder_name    VARCHAR(100) NOT NULL,
    PRIMARY KEY (ifsc, account_number)
);

CREATE TABLE beneficiary_otp (
    beneficiary_id BIGINT PRIMARY KEY,
    otp_hash       VARCHAR(100) NOT NULL,
    expires_at     DATETIME     NOT NULL,
    attempts       INT          NOT NULL DEFAULT 0
);

INSERT INTO ifsc_code VALUES ('DEMO0000001', 'Demo Bank');
INSERT INTO mock_bank_account VALUES ('DEMO0000001', '1234567890', 'Ravi Kumar');

ALTER TABLE beneficiary
    ADD COLUMN ifsc VARCHAR(11),
    ADD COLUMN failure_reason VARCHAR(255),
    MODIFY status VARCHAR(20) NOT NULL;