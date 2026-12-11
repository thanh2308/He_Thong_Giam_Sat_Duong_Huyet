ALTER TABLE users ADD COLUMN enabled BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE audit_logs ADD COLUMN details TEXT;
CREATE INDEX audit_patient_time ON audit_logs(patient_id,created_at);
