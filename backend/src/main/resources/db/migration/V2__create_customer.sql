CREATE TABLE customer (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name     VARCHAR(255) NOT NULL,
    phone_number  VARCHAR(30)  NOT NULL,
    date_of_birth DATE         NOT NULL,
    address       VARCHAR(500) NOT NULL,
    created_at    TIMESTAMP    NOT NULL,
    updated_at    TIMESTAMP    NOT NULL,
    app_user_id   BIGINT       NOT NULL,
    CONSTRAINT uk_customer_app_user UNIQUE (app_user_id),
    CONSTRAINT fk_customer_app_user FOREIGN KEY (app_user_id) REFERENCES app_user(id)
);
