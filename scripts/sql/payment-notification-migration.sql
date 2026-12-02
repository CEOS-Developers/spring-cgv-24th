-- Apply once to the MySQL schema containing the payment table.
CREATE TABLE payment_notification (
    payment_id BIGINT NOT NULL,
    message VARCHAR(255) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (payment_id),
    CONSTRAINT fk_payment_notification_payment
        FOREIGN KEY (payment_id) REFERENCES payment (payment_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
