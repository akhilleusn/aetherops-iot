package com.aetherops.iot;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TelemetryReadingRepository extends JpaRepository<TelemetryReading, UUID> {

    List<TelemetryReading> findByTenantIdAndDeviceIdOrderByRecordedAtDesc(UUID tenantId, UUID deviceId, Pageable pageable);
}
