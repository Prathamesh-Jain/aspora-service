-- Schema for the aspora-service MySQL database (aspora_service).
-- The table name contains a hyphen, so it must always be quoted with backticks.

CREATE TABLE IF NOT EXISTS `temp-table` (
    id BIGINT NOT NULL AUTO_INCREMENT,
    PRIMARY KEY (id)
) ENGINE = InnoDB;

-- Users of the wallet system. users.id is the user id.
CREATE TABLE IF NOT EXISTS users (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    name        VARCHAR(100) NOT NULL,
    email       VARCHAR(255) NOT NULL,
    phone       VARCHAR(20)  NULL,
    status      VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT uk_users_phone UNIQUE (phone)
) ENGINE = InnoDB;

-- One wallet per user for now (uk_wallets_user_id). To allow several wallets per user later,
-- replace uk_wallets_user_id with UNIQUE (user_id, currency); nothing else references user_id.
CREATE TABLE IF NOT EXISTS wallets (
    id          BIGINT         NOT NULL AUTO_INCREMENT,
    user_id     BIGINT         NOT NULL,
    balance     DECIMAL(19, 2) NOT NULL DEFAULT 0.00,
    currency    CHAR(3)        NOT NULL DEFAULT 'INR',
    status      VARCHAR(20)    NOT NULL DEFAULT 'ACTIVE',
    version     BIGINT         NOT NULL DEFAULT 0,
    created_at  DATETIME(6)    NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  DATETIME(6)    NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_wallets_user_id UNIQUE (user_id),
    CONSTRAINT fk_wallets_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT chk_wallets_balance_non_negative CHECK (balance >= 0)
) ENGINE = InnoDB;

-- Money movements. TRANSFER: from + to wallet; DEPOSIT: to wallet only; WITHDRAWAL: from wallet only.
CREATE TABLE IF NOT EXISTS transactions (
    id                  BIGINT         NOT NULL AUTO_INCREMENT,
    idempotency_key     VARCHAR(64)    NOT NULL,
    transaction_type    VARCHAR(20)    NOT NULL,
    from_wallet_id      BIGINT         NULL,
    to_wallet_id        BIGINT         NULL,
    amount              DECIMAL(19, 2) NOT NULL,
    currency            CHAR(3)        NOT NULL DEFAULT 'INR',
    status              VARCHAR(20)    NOT NULL DEFAULT 'PENDING',
    description         VARCHAR(255)   NULL,
    failure_code        VARCHAR(50)    NULL,
    failure_reason      VARCHAR(255)   NULL,
    external_reference  VARCHAR(100)   NULL,
    version             BIGINT         NOT NULL DEFAULT 0,
    completed_at        DATETIME(6)    NULL,
    created_at          DATETIME(6)    NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at          DATETIME(6)    NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_transactions_idempotency_key UNIQUE (idempotency_key),
    CONSTRAINT fk_transactions_from_wallet FOREIGN KEY (from_wallet_id) REFERENCES wallets (id),
    CONSTRAINT fk_transactions_to_wallet FOREIGN KEY (to_wallet_id) REFERENCES wallets (id),
    CONSTRAINT chk_transactions_amount_positive CHECK (amount > 0),
    CONSTRAINT chk_transactions_has_wallet CHECK (from_wallet_id IS NOT NULL OR to_wallet_id IS NOT NULL),
    CONSTRAINT chk_transactions_distinct_wallets CHECK (from_wallet_id IS NULL OR to_wallet_id IS NULL
                                                        OR from_wallet_id <> to_wallet_id),
    INDEX idx_transactions_from_wallet_created (from_wallet_id, created_at),
    INDEX idx_transactions_to_wallet_created (to_wallet_id, created_at),
    INDEX idx_transactions_status_created (status, created_at)
) ENGINE = InnoDB;
