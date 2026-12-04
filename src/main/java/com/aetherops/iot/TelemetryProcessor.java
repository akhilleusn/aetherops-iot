package com.aetherops.iot;

import com.aetherops.common.exception.ResourceNotFoundException;
import com.aetherops.incident.model.IncidentSeverity;
import com.aetherops.monitoring.service.MonitoringAlertIngestionService;
import com.aetherops.monitoring.service.MonitoringAlertIngestionService.AlertSignal;
import com.aetherops.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class TelemetryProcessor {

    static final String ALERT_NAME = "iot-threshold";
    static final Duration COMMAND_COOLDOWN = Duration.ofSeconds(30);

    private final IotDeviceRepository deviceRepository;
    private final TelemetryReadingRepository readingRepository;
    private final DeviceCommandRepository commandRepository;
    private final MonitoringAlertIngestionService alertIngestionService;
    private final TelemetryArchiveService archiveService;

    @Transactional
    public Optional<DeviceCommand> process(UUID deviceId, TelemetryMessage message) {
        IotDevice device = deviceRepository.findByIdAndTenantId(deviceId, TenantContext.get())
                .orElseThrow(() -> new ResourceNotFoundException("Device not found: " + deviceId));

        Instant now = Instant.now();
        Instant recordedAt = message.timestamp() != null ? message.timestamp() : now;

        TelemetryReading reading = readingRepository.save(TelemetryReading.builder()
                .tenantId(device.getTenantId())
                .deviceId(device.getId())
                .temperature(message.temperature())
                .vibration(message.vibration())
                .rpm(message.rpm())
                .recordedAt(recordedAt)
                .receivedAt(now)
                .build());
        archiveService.enqueue(device, reading);

        device.setLastSeenAt(now);
        ThresholdEvaluator.Evaluation evaluation = ThresholdEvaluator.evaluate(device, message);

        Optional<DeviceCommand> command = Optional.empty();
        if (evaluation.breached()) {
            alertIngestionService.ingest(signal(device, evaluation, true, recordedAt));
            device.setAlarmActive(true);
            if (cooldownPassed(device, now)) {
                command = Optional.of(record(device, evaluation.command(),
                        "Threshold breached: " + String.join(", ", evaluation.breaches()), now));
            }
        } else if (device.isAlarmActive()) {
            alertIngestionService.ingest(signal(device, evaluation, false, recordedAt));
            device.setAlarmActive(false);
            command = Optional.of(record(device, DeviceCommand.Type.RESUME, "All readings back within thresholds", now));
        }

        deviceRepository.save(device);
        return command;
    }

    private boolean cooldownPassed(IotDevice device, Instant now) {
        return device.getLastCommandAt() == null
                || device.getLastCommandAt().plus(COMMAND_COOLDOWN).isBefore(now);
    }

    private DeviceCommand record(IotDevice device, DeviceCommand.Type type, String reason, Instant now) {
        device.setLastCommandAt(now);
        return commandRepository.save(DeviceCommand.builder()
                .tenantId(device.getTenantId())
                .deviceId(device.getId())
                .command(type)
                .reason(reason)
                .source(DeviceCommand.Source.AUTOMATIC)
                .sentAt(now)
                .build());
    }

    private AlertSignal signal(IotDevice device, ThresholdEvaluator.Evaluation evaluation, boolean firing, Instant at) {
        String title = "Machine " + device.getName() + " exceeded safe operating limits";
        String description = firing
                ? "Device " + device.getDeviceKey() + (device.getLocation() != null ? " at " + device.getLocation() : "")
                  + " reported: " + String.join(", ", evaluation.breaches())
                : "Device " + device.getDeviceKey() + " is back within thresholds";
        return new AlertSignal(
                device.getTenantId(),
                device.getProjectId(),
                device.serviceId(),
                ALERT_NAME,
                title,
                description,
                firing ? evaluation.severity() : IncidentSeverity.LOW,
                firing,
                "factory",
                at);
    }
}
