package com.aetherops.iot;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DeviceCommandRepository extends JpaRepository<DeviceCommand, UUID> {

    List<DeviceCommand> findByTenantIdAndDeviceIdOrderBySentAtDesc(UUID tenantId, UUID deviceId, Pageable pageable);
}
