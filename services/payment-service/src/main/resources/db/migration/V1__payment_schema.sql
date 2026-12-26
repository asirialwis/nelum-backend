CREATE TABLE banks (
    code VARCHAR2(4)  NOT NULL PRIMARY KEY,
    name VARCHAR2(80) NOT NULL
);

CREATE TABLE billers (
    code              VARCHAR2(20)  NOT NULL PRIMARY KEY,
    name              VARCHAR2(80)  NOT NULL,
    category          VARCHAR2(20)  NOT NULL,
    reference_label   VARCHAR2(40)  NOT NULL,
    reference_pattern VARCHAR2(100) NOT NULL
);

CREATE TABLE payees (
    id             VARCHAR2(36) NOT NULL PRIMARY KEY,
    customer_id    VARCHAR2(36) NOT NULL,
    nickname       VARCHAR2(40) NOT NULL,
    bank_code      VARCHAR2(4)  NOT NULL REFERENCES banks (code),
    account_number VARCHAR2(20) NOT NULL,
    account_name   VARCHAR2(80) NOT NULL,
    created_at     TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_payees_account UNIQUE (customer_id, bank_code, account_number)
);

CREATE TABLE payments (
    id                  VARCHAR2(36)  NOT NULL PRIMARY KEY,
    customer_id         VARCHAR2(36)  NOT NULL,
    type                VARCHAR2(20)  NOT NULL CHECK (type IN ('OWN_ACCOUNT', 'INTERNAL', 'CEFTS', 'BILL')),
    status              VARCHAR2(25)  NOT NULL CHECK (status IN
        ('PENDING_AUTHORISATION', 'PROCESSING', 'DEBITED', 'COMPLETED', 'FAILED', 'REVERSED', 'EXPIRED')),
    source_account      VARCHAR2(20)  NOT NULL,
    destination_account VARCHAR2(40)  NOT NULL,
    destination_bank    VARCHAR2(4),
    destination_name    VARCHAR2(80)  NOT NULL,
    biller_code         VARCHAR2(20)  REFERENCES billers (code),
    amount              NUMBER(19, 2) NOT NULL CHECK (amount > 0),
    fee                 NUMBER(19, 2) NOT NULL CHECK (fee >= 0),
    currency            VARCHAR2(3)   NOT NULL,
    note                VARCHAR2(60),
    idempotency_key     VARCHAR2(64)  NOT NULL,
    limit_date          DATE,
    failure_code        VARCHAR2(40),
    network_reference   VARCHAR2(40),
    created_at          TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    updated_at          TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_payments_idempotency UNIQUE (customer_id, idempotency_key)
);
CREATE INDEX ix_payments_customer ON payments (customer_id, created_at);
CREATE INDEX ix_payments_recovery ON payments (status, updated_at);

CREATE TABLE daily_usage (
    customer_id VARCHAR2(36)  NOT NULL,
    usage_date  DATE          NOT NULL,
    amount      NUMBER(19, 2) NOT NULL,
    CONSTRAINT pk_daily_usage PRIMARY KEY (customer_id, usage_date)
);

-- Events are written in the same transaction as the state change, then relayed to Kafka.
CREATE TABLE outbox_events (
    id           VARCHAR2(36)   NOT NULL PRIMARY KEY,
    message_key  VARCHAR2(36)   NOT NULL,
    payload      VARCHAR2(4000) NOT NULL,
    created_at   TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    published_at TIMESTAMP(6) WITH TIME ZONE
);
CREATE INDEX ix_outbox_unpublished ON outbox_events (published_at, created_at);

-- A few institutions to start with. Load the full list from the LankaPay participant directory.
INSERT INTO banks (code, name) VALUES
    ('9001', 'Nelum'),
    ('7010', 'Bank of Ceylon'),
    ('7056', 'Commercial Bank'),
    ('7083', 'Hatton National Bank'),
    ('7162', 'Nations Trust Bank'),
    ('7214', 'NDB Bank'),
    ('7278', 'Sampath Bank');
