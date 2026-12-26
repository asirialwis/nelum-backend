CREATE TABLE notifications (
    id          VARCHAR2(36)  NOT NULL PRIMARY KEY,
    event_id    VARCHAR2(36)  NOT NULL UNIQUE, -- Kafka may deliver twice; the customer is told once
    customer_id VARCHAR2(36)  NOT NULL,
    title       VARCHAR2(100) NOT NULL,
    body        VARCHAR2(400) NOT NULL,
    created_at  TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    read_at     TIMESTAMP(6) WITH TIME ZONE
);
CREATE INDEX ix_notifications_customer ON notifications (customer_id, created_at);
