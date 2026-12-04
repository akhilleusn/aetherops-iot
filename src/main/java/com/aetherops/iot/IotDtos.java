package com.aetherops.iot;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class IotDtos {

    private IotDtos() {}

    public record RegisterDeviceRequest(
            @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{3,100}", message = "deviceKey must be 3-100 letters, digits, '-' or '_'")
            String deviceKey,
            @NotBlank @Size(max = 255) String name,
            @Size(max = 255) String location,
            UUID projectId,
            @NotNull @Positive Double maxTemperature,
            @NotNull @Positive Double maxVibration,
            @NotNull @Positive Double maxRpm
    ) {}

    public record UpdateThresholdsRequest(
            @NotNull @Positive Double maxTemperature,
            @NotNull @Positive Double maxVibration,
            @NotNull @Positive Double maxRpm
    ) {}

    public record SendCommandRequest(
            @NotNull DeviceCommand.Type command,
            @Size(max = 500) String reason
    ) {}

    public record DeviceResponse(
            UUID id,
            String deviceKey,
            String name,
            String location,
            UUID projectId,
            double maxTemperature,
            double maxVibration,
            double maxRpm,
            boolean alarmActive,
            Instant lastSeenAt,
            Instant createdAt
    ) {
        static DeviceResponse from(IotDevice d) {
            return new DeviceResponse(d.getId(), d.getDeviceKey(), d.getName(), d.getLocation(), d.getProjectId(),
                    d.getMaxTemperature(), d.getMaxVibration(), d.getMaxRpm(), d.isAlarmActive(),
                    d.getLastSeenAt(), d.getCreatedAt());
        }
    }

    public record TelemetryResponse(
            double temperature,
            double vibration,
            double rpm,
            Instant recordedAt
    ) {
        static TelemetryResponse from(TelemetryReading r) {
            return new TelemetryResponse(r.getTemperature(), r.getVibration(), r.getRpm(), r.getRecordedAt());
        }
    }

    public record CommandResponse(
            UUID id,
            DeviceCommand.Type command,
            String reason,
            DeviceCommand.Source source,
            Instant sentAt,
            Boolean delivered
    ) {
        static CommandResponse from(DeviceCommand c, Boolean delivered) {
            return new CommandResponse(c.getId(), c.getCommand(), c.getReason(), c.getSource(), c.getSentAt(), delivered);
        }
    }
}
