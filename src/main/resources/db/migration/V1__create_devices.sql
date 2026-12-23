-- Baseline: the schema exactly as Hibernate (ddl-auto=update) used to create it.
-- Kept as-is so databases created before Flyway can be baselined at version 1.
CREATE TABLE devices
(
    id            uuid         NOT NULL PRIMARY KEY,
    name          varchar(255) NOT NULL,
    brand         varchar(255) NOT NULL,
    state         varchar(255) NOT NULL,
    creation_time timestamp(6) with time zone
);

CREATE INDEX idx_devices_brand ON devices (brand);
CREATE INDEX idx_devices_state ON devices (state);
