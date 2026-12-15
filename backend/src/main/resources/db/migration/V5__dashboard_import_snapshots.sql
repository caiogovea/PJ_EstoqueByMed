CREATE TABLE dashboard_imports (
    id UUID PRIMARY KEY,
    status VARCHAR(24) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    file_sha256 VARCHAR(64) NOT NULL,
    imported_by VARCHAR(160),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    activated_at TIMESTAMP,
    row_counts JSONB NOT NULL DEFAULT '{}'::jsonb,
    report JSONB NOT NULL DEFAULT '{}'::jsonb,
    payload JSONB,
    duplicate_content BOOLEAN NOT NULL DEFAULT FALSE,
    active BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT ck_dashboard_import_status CHECK (status IN ('VALIDATED','ACTIVE','FAILED','SUPERSEDED'))
);

CREATE UNIQUE INDEX uk_dashboard_import_active ON dashboard_imports(active) WHERE active = TRUE;
CREATE INDEX idx_dashboard_import_created ON dashboard_imports(created_at DESC);
