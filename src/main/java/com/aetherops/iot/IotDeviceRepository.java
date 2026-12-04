package com.aetherops.iot;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IotDeviceRepository extends JpaRepository<IotDevice, UUID> {

    Optional<IotDevice> findByDeviceKey(String deviceKey);

    Optional<IotDevice> findByIdAndTenantId(UUID id, UUID tenantId);

    List<IotDevice> findByTenantIdOrderByCreatedAtDesc(UUID tenantId);

    boolean existsByDeviceKey(String deviceKey);
}
