CREATE TABLE users (
 id VARCHAR(36) PRIMARY KEY, email VARCHAR(200) NOT NULL UNIQUE,
 password_hash VARCHAR(100) NOT NULL, name VARCHAR(150) NOT NULL,
 role VARCHAR(20) NOT NULL CHECK (role IN ('PATIENT','DOCTOR','NUTRITIONIST','ADMIN'))
);
CREATE TABLE sessions (
 token_hash VARCHAR(64) PRIMARY KEY, user_id VARCHAR(36) NOT NULL REFERENCES users(id),
 expires_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE TABLE patient_profiles (
 id VARCHAR(36) PRIMARY KEY REFERENCES users(id), age INT NOT NULL, height_cm DOUBLE PRECISION NOT NULL,
 weight_kg DOUBLE PRECISION NOT NULL, diabetes_type VARCHAR(50) NOT NULL,
 medications VARCHAR(1000) NOT NULL, conditions VARCHAR(1000) NOT NULL, allergies VARCHAR(1000) NOT NULL
);
CREATE TABLE care_assignments (
 clinician_id VARCHAR(36) NOT NULL REFERENCES users(id), patient_id VARCHAR(36) NOT NULL REFERENCES patient_profiles(id),
 PRIMARY KEY (clinician_id, patient_id)
);
CREATE TABLE glucose_targets (
 id VARCHAR(36) PRIMARY KEY, patient_id VARCHAR(36) NOT NULL REFERENCES patient_profiles(id),
 version INT NOT NULL, fasting_low DOUBLE PRECISION NOT NULL, fasting_high DOUBLE PRECISION NOT NULL,
 postmeal_high DOUBLE PRECISION NOT NULL, meal_carb_min DOUBLE PRECISION NOT NULL,
 meal_carb_max DOUBLE PRECISION NOT NULL, meal_kcal_min DOUBLE PRECISION NOT NULL,
 meal_kcal_max DOUBLE PRECISION NOT NULL, approved_by VARCHAR(36) NOT NULL REFERENCES users(id),
 approved_at TIMESTAMP WITH TIME ZONE NOT NULL, UNIQUE(patient_id,version)
);
CREATE TABLE glucose_readings (
 id VARCHAR(36) PRIMARY KEY, patient_id VARCHAR(36) NOT NULL REFERENCES patient_profiles(id),
 value_mgdl DOUBLE PRECISION NOT NULL CHECK(value_mgdl > 0), original_value DOUBLE PRECISION NOT NULL,
 original_unit VARCHAR(10) NOT NULL, measured_at TIMESTAMP WITH TIME ZONE NOT NULL,
 context VARCHAR(20) NOT NULL, source VARCHAR(20) NOT NULL, quality VARCHAR(20) NOT NULL,
 symptoms VARCHAR(500) NOT NULL, needs_assistance BOOLEAN NOT NULL,
 idempotency_key VARCHAR(100) NOT NULL, created_at TIMESTAMP WITH TIME ZONE NOT NULL,
 UNIQUE(patient_id,idempotency_key)
);
CREATE INDEX readings_patient_time ON glucose_readings(patient_id,measured_at);
CREATE TABLE alerts (
 id VARCHAR(36) PRIMARY KEY, patient_id VARCHAR(36) NOT NULL REFERENCES patient_profiles(id),
 reading_id VARCHAR(36) NOT NULL REFERENCES glucose_readings(id), target_id VARCHAR(36) NOT NULL REFERENCES glucose_targets(id),
 severity VARCHAR(20) NOT NULL, rule_code VARCHAR(40) NOT NULL, message VARCHAR(2000) NOT NULL,
 status VARCHAR(20) NOT NULL CHECK(status IN ('PENDING','DELIVERED','ACKNOWLEDGED','RESOLVED')),
 created_at TIMESTAMP WITH TIME ZONE NOT NULL, updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
 escalated_at TIMESTAMP WITH TIME ZONE, resolved_by VARCHAR(36) REFERENCES users(id)
);
CREATE TABLE meal_plans (
 id VARCHAR(36) PRIMARY KEY, patient_id VARCHAR(36) NOT NULL REFERENCES patient_profiles(id),
 target_id VARCHAR(36) NOT NULL REFERENCES glucose_targets(id), payload TEXT NOT NULL,
 created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE TABLE meal_logs (
 id VARCHAR(36) PRIMARY KEY, patient_id VARCHAR(36) NOT NULL REFERENCES patient_profiles(id),
 plan_id VARCHAR(36) NOT NULL REFERENCES meal_plans(id), started_at TIMESTAMP WITH TIME ZONE NOT NULL,
 payload TEXT NOT NULL, notes VARCHAR(1000) NOT NULL, created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE TABLE meal_glucose_links (
 meal_id VARCHAR(36) NOT NULL REFERENCES meal_logs(id), reading_id VARCHAR(36) NOT NULL REFERENCES glucose_readings(id),
 phase VARCHAR(10) NOT NULL, PRIMARY KEY(meal_id,reading_id)
);
CREATE TABLE audit_logs (
 id VARCHAR(36) PRIMARY KEY, actor_id VARCHAR(36) NOT NULL REFERENCES users(id),
 patient_id VARCHAR(36), action VARCHAR(100) NOT NULL, created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
