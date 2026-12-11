CREATE TABLE food_catalog (
 id VARCHAR(60) PRIMARY KEY,
 created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE TABLE food_catalog_versions (
 food_id VARCHAR(60) NOT NULL REFERENCES food_catalog(id),
 version INTEGER NOT NULL,
 payload TEXT NOT NULL,
 state VARCHAR(30) NOT NULL,
 reason VARCHAR(500) NOT NULL,
 created_by VARCHAR(36) NOT NULL REFERENCES users(id),
 reviewed_by VARCHAR(36) REFERENCES users(id),
 created_at TIMESTAMP WITH TIME ZONE NOT NULL,
 reviewed_at TIMESTAMP WITH TIME ZONE,
 PRIMARY KEY(food_id,version)
);
