CREATE TABLE notification_devices (
 id VARCHAR(64) PRIMARY KEY,
 user_id VARCHAR(36) NOT NULL REFERENCES users(id),
 push_token VARCHAR(250) NOT NULL,
 session_hash VARCHAR(64) NOT NULL,
 enabled BOOLEAN NOT NULL DEFAULT TRUE,
 created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE TABLE notification_deliveries (
 id VARCHAR(36) PRIMARY KEY,
 alert_id VARCHAR(36) NOT NULL REFERENCES alerts(id),
 device_id VARCHAR(64) NOT NULL REFERENCES notification_devices(id),
 state VARCHAR(30) NOT NULL,
 attempts INTEGER NOT NULL DEFAULT 0,
 next_at TIMESTAMP WITH TIME ZONE NOT NULL,
 ticket_id VARCHAR(150),
 provider_code VARCHAR(100),
 updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
 UNIQUE(alert_id,device_id)
);
CREATE INDEX notification_due ON notification_deliveries(state,next_at);
