CREATE TABLE report_execution (
    report_id UUID PRIMARY KEY,
    status VARCHAR(32) NOT NULL,
    started_at TIMESTAMPTZ NOT NULL,
    completed_at TIMESTAMPTZ,
    duration_ms BIGINT CHECK (duration_ms >= 0),
    thread_name VARCHAR(255),
    error_message TEXT
);
