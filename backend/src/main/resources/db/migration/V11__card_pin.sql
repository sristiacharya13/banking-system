CREATE TABLE card_pin (
    card_id         BIGINT PRIMARY KEY,
    pin_hash        VARCHAR(100) NOT NULL,
    failed_attempts INT          NOT NULL DEFAULT 0,
    updated_at      DATETIME     NOT NULL
);