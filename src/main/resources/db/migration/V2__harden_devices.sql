-- Optimistic locking: Hibernate increments this on every update (@Version).
ALTER TABLE devices
    ADD COLUMN version bigint NOT NULL DEFAULT 0;

-- creation_time was nullable by accident; the API always sets it.
UPDATE devices
SET creation_time = now()
WHERE creation_time IS NULL;
ALTER TABLE devices
    ALTER COLUMN creation_time SET NOT NULL;

-- Last line of defence: the entity and the DTOs already reject these values,
-- the database makes sure nothing else (scripts, other services) can store them.
ALTER TABLE devices
    ADD CONSTRAINT ck_devices_name_not_blank CHECK (char_length(btrim(name)) > 0),
    ADD CONSTRAINT ck_devices_brand_not_blank CHECK (char_length(btrim(brand)) > 0),
    ADD CONSTRAINT ck_devices_state_valid CHECK (state IN ('AVAILABLE', 'IN_USE', 'INACTIVE'));
