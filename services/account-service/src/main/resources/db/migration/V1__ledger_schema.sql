CREATE TABLE accounts (
    id             VARCHAR2(36)  NOT NULL PRIMARY KEY,
    account_number VARCHAR2(20)  NOT NULL UNIQUE,
    customer_id    VARCHAR2(36),
    holder_name    VARCHAR2(120) NOT NULL,
    product_name   VARCHAR2(80)  NOT NULL,
    type           VARCHAR2(20)  NOT NULL CHECK (type IN ('SAVINGS', 'CURRENT', 'INTERNAL')),
    status         VARCHAR2(20)  NOT NULL CHECK (status IN ('ACTIVE', 'FROZEN', 'CLOSED')),
    currency       VARCHAR2(3)   NOT NULL,
    -- NULL for INTERNAL accounts: their balance is the sum of their entries, so busy accounts such as
    -- fee income never become a lock that every payment has to queue for.
    balance        NUMBER(19, 2),
    created_at     TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT ck_accounts_balance CHECK (
        (type = 'INTERNAL' AND balance IS NULL AND customer_id IS NULL)
        OR (type <> 'INTERNAL' AND balance >= 0 AND customer_id IS NOT NULL))
);
CREATE INDEX ix_accounts_customer ON accounts (customer_id);

CREATE TABLE journals (
    id           VARCHAR2(36) NOT NULL PRIMARY KEY,
    reference    VARCHAR2(64) NOT NULL UNIQUE,
    request_hash VARCHAR2(64) NOT NULL,
    posted_at    TIMESTAMP(6) WITH TIME ZONE NOT NULL
);

-- Append-only. Mistakes are corrected with a reversing journal, never with UPDATE or DELETE.
CREATE TABLE ledger_entries (
    id            NUMBER(19) GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    journal_id    VARCHAR2(36)  NOT NULL REFERENCES journals (id),
    account_id    VARCHAR2(36)  NOT NULL REFERENCES accounts (id),
    direction     VARCHAR2(6)   NOT NULL CHECK (direction IN ('DEBIT', 'CREDIT')),
    amount        NUMBER(19, 2) NOT NULL CHECK (amount > 0),
    balance_after NUMBER(19, 2),
    description   VARCHAR2(140) NOT NULL,
    posted_at     TIMESTAMP(6) WITH TIME ZONE NOT NULL
);
CREATE INDEX ix_ledger_entries_account ON ledger_entries (account_id, id);
CREATE INDEX ix_ledger_entries_journal ON ledger_entries (journal_id);

CREATE OR REPLACE TRIGGER trg_ledger_entries_append_only
BEFORE UPDATE OR DELETE ON ledger_entries
BEGIN
    RAISE_APPLICATION_ERROR(-20001, 'ledger_entries is append-only');
END;
/

-- The bank's own accounts, needed in every environment.
INSERT INTO accounts (id, account_number, holder_name, product_name, type, status, currency, created_at) VALUES
    ('b0000000-0000-4000-8000-000000000001', 'GL-CEFTS-CLEARING', 'Nelum', 'CEFTS clearing', 'INTERNAL', 'ACTIVE', 'LKR', SYSTIMESTAMP),
    ('b0000000-0000-4000-8000-000000000002', 'GL-FEE-INCOME', 'Nelum', 'Fee income', 'INTERNAL', 'ACTIVE', 'LKR', SYSTIMESTAMP),
    ('b0000000-0000-4000-8000-000000000003', 'GL-BILLER-SETTLEMENT', 'Nelum', 'Biller settlement', 'INTERNAL', 'ACTIVE', 'LKR', SYSTIMESTAMP),
    ('b0000000-0000-4000-8000-000000000004', 'GL-CASH', 'Nelum', 'Cash and external funding', 'INTERNAL', 'ACTIVE', 'LKR', SYSTIMESTAMP);
