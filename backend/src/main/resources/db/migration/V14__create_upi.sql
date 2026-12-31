CREATE TABLE upi_id (
    vpa        VARCHAR(50) PRIMARY KEY,
    user_id    BIGINT      NOT NULL UNIQUE,
    account_id BIGINT      NOT NULL,
    CONSTRAINT fk_upi_account FOREIGN KEY (account_id) REFERENCES account(id)
);

CREATE TABLE upi_pin (
    user_id         BIGINT       PRIMARY KEY,
    pin_hash        VARCHAR(100) NOT NULL,
    failed_attempts INT          NOT NULL DEFAULT 0
);

CREATE TABLE upi_demo (
    vpa  VARCHAR(50)  PRIMARY KEY,
    name VARCHAR(100) NOT NULL
);

INSERT INTO upi_demo VALUES
    ('priya@demobank', 'Priya Sharma'),
    ('arjun@demobank', 'Arjun Mehta'),
    ('sneha@testbank', 'Sneha Iyer');

CREATE TABLE upi_transfer (
    reference  VARCHAR(30)  PRIMARY KEY,
    payee_vpa  VARCHAR(50)  NOT NULL,
    payee_name VARCHAR(100) NOT NULL,
    CONSTRAINT fk_upi_transfer FOREIGN KEY (reference) REFERENCES transfer(reference)
);