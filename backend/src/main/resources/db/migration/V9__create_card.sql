CREATE TABLE card (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    account_id  BIGINT       NOT NULL,
    reference   VARCHAR(36)  NOT NULL UNIQUE,
    last4       VARCHAR(4)   NOT NULL,
    status      VARCHAR(20)  NOT NULL,
    expiry_date DATE,
    remarks     VARCHAR(255),
    updated_by  VARCHAR(255) NOT NULL,
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6)  NOT NULL,
    version     BIGINT       NOT NULL DEFAULT 0,
    -- one open card per account
    open_key BIGINT GENERATED ALWAYS AS
        (IF(status NOT IN ('REJECTED', 'BLOCKED'), account_id, NULL)) STORED UNIQUE
);