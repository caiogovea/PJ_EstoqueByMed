ALTER TABLE dashboard_imports
    ADD COLUMN data_cutoff_at TIMESTAMP;

UPDATE dashboard_imports
SET data_cutoff_at = activated_at
WHERE active = TRUE AND data_cutoff_at IS NULL;
