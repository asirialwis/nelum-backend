-- *_enc columns hold ciphertext (see FieldEncryptor); *_bidx columns are keyed hashes for lookup and uniqueness.
CREATE TABLE customers (
    id            VARCHAR2(36)   NOT NULL PRIMARY KEY,
    full_name_enc VARCHAR2(1024) NOT NULL,
    nic_enc       VARCHAR2(512)  NOT NULL,
    nic_bidx      VARCHAR2(64)   NOT NULL UNIQUE,
    email_enc     VARCHAR2(1024) NOT NULL,
    phone_enc     VARCHAR2(512)  NOT NULL,
    address_enc   VARCHAR2(2048) NOT NULL,
    kyc_status    VARCHAR2(20)   NOT NULL CHECK (kyc_status IN ('PENDING', 'VERIFIED', 'REJECTED')),
    created_at    TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    updated_at    TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    version       NUMBER(19)     DEFAULT 0 NOT NULL
);
