CREATE TABLE iot_devices (
    id                 UUID             NOT NULL DEFAULT gen_random_uuid() PRIMARY KEY,
    tenant_id          UUID             NOT NULL,
    project_id         UUID,
    device_key         VARCHAR(100)     NOT NULL UNIQUE,
    name               VARCHAR(255)     NOT NULL,
    location           VARCHAR(255),
    max_temperature    DOUBLE PRECISION NOT NULL,
    max_vibration      DOUBLE PRECISION NOT NULL,
    max_rpm            DOUBLE PRECISION NOT NULL,
    alarm_active       BOOLEAN          NOT NULL DEFAULT FALSE,
    last_seen_at       TIMESTAMPTZ,
    last_command_at    TIMESTAMPTZ,
    created_at         TIMESTAMPTZ      NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_iot_devices_tenant ON iot_devices (tenant_id);

CREATE TABLE iot_telemetry (
    id           UUID             NOT NULL DEFAULT gen_random_uuid() PRIMARY KEY,
    tenant_id    UUID             NOT NULL,
    device_id    UUID             NOT NULL REFERENCES iot_devices (id) ON DELETE CASCADE,
    temperature  DOUBLE PRECISION NOT NULL,
    vibration    DOUBLE PRECISION NOT NULL,
    rpm          DOUBLE PRECISION NOT NULL,
    recorded_at  TIMESTAMPTZ      NOT NULL,
    received_at  TIMESTAMPTZ      NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_iot_telemetry_device_time ON iot_telemetry (device_id, recorded_at DESC);

CREATE TABLE iot_device_commands (
    id          UUID         NOT NULL DEFAULT gen_random_uuid() PRIMARY KEY,
    tenant_id   UUID         NOT NULL,
    device_id   UUID         NOT NULL REFERENCES iot_devices (id) ON DELETE CASCADE,
    command     VARCHAR(50)  NOT NULL,
    reason      VARCHAR(500),
    source      VARCHAR(20)  NOT NULL,
    sent_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_iot_device_commands_device_time ON iot_device_commands (device_id, sent_at DESC);

ALTER TABLE iot_telemetry       ENABLE ROW LEVEL SECURITY;
ALTER TABLE iot_device_commands ENABLE ROW LEVEL SECURITY;
ALTER TABLE iot_telemetry       FORCE ROW LEVEL SECURITY;
ALTER TABLE iot_device_commands FORCE ROW LEVEL SECURITY;

CREATE POLICY tenant_isolation ON iot_telemetry
    USING (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid);
CREATE POLICY tenant_isolation ON iot_device_commands
    USING (tenant_id = NULLIF(current_setting('app.tenant_id', true), '')::uuid);
