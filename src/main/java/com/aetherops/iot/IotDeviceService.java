package com.aetherops.iot;

import com.aetherops.common.exception.ResourceNotFoundException;
import com.aetherops.iot.IotDtos.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class IotDeviceService {

    static final int MAX_HISTORY = 1000;

    private final IotDeviceRepository deviceRepository;
    private final TelemetryReadingRepository readingRepository;
    private final DeviceCommandRepository commandRepository;
    private final DeviceCommandService commandService;

    @Transactional
    public DeviceResponse register(UUID tenantId, RegisterDeviceRequest request) {
        IotDevice saved = deviceRepository.saveAndFlush(IotDevice.builder()
                .tenantId(tenantId)
                .projectId(request.projectId())
                .deviceKey(request.deviceKey())
                .name(request.name())
                .location(request.location())
                .maxTemperature(request.maxTemperature())
                .maxVibration(request.maxVibration())
                .maxRpm(request.maxRpm())
                .build());
        return DeviceResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<DeviceResponse> list(UUID tenantId) {
        return deviceRepository.findByTenantIdOrderByCreatedAtDesc(tenantId).stream()
                .map(DeviceResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public DeviceResponse get(UUID tenantId, UUID deviceId) {
        return DeviceResponse.from(find(tenantId, deviceId));
    }

    @Transactional
    public DeviceResponse updateThresholds(UUID tenantId, UUID deviceId, UpdateThresholdsRequest request) {
        IotDevice device = find(tenantId, deviceId);
        device.setMaxTemperature(request.maxTemperature());
        device.setMaxVibration(request.maxVibration());
        device.setMaxRpm(request.maxRpm());
        return DeviceResponse.from(deviceRepository.save(device));
    }

    @Transactional(readOnly = true)
    public List<TelemetryResponse> telemetry(UUID tenantId, UUID deviceId, int limit) {
        find(tenantId, deviceId);
        int size = Math.max(1, Math.min(limit, MAX_HISTORY));
        return readingRepository.findByTenantIdAndDeviceIdOrderByRecordedAtDesc(tenantId, deviceId, PageRequest.of(0, size))
                .stream()
                .map(TelemetryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CommandResponse> commands(UUID tenantId, UUID deviceId, int limit) {
        find(tenantId, deviceId);
        int size = Math.max(1, Math.min(limit, MAX_HISTORY));
        return commandRepository.findByTenantIdAndDeviceIdOrderBySentAtDesc(tenantId, deviceId, PageRequest.of(0, size))
                .stream()
                .map(c -> CommandResponse.from(c, null))
                .toList();
    }

    @Transactional
    public CommandResponse sendCommand(UUID tenantId, UUID deviceId, SendCommandRequest request) {
        IotDevice device = find(tenantId, deviceId);
        Instant now = Instant.now();
        DeviceCommand command = commandRepository.save(DeviceCommand.builder()
                .tenantId(tenantId)
                .deviceId(device.getId())
                .command(request.command())
                .reason(request.reason() != null ? request.reason() : "Manual command from operator")
                .source(DeviceCommand.Source.MANUAL)
                .sentAt(now)
                .build());
        device.setLastCommandAt(now);
        deviceRepository.save(device);
        boolean delivered = commandService.publish(device.getDeviceKey(), command);
        return CommandResponse.from(command, delivered);
    }

    private IotDevice find(UUID tenantId, UUID deviceId) {
        return deviceRepository.findByIdAndTenantId(deviceId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Device not found: " + deviceId));
    }
}
