package com.aetherops.iot;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "iot_devices")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IotDevice {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "project_id")
    private UUID projectId;

    @Column(name = "device_key", nullable = false, unique = true, length = 100)
    private String deviceKey;

    @Column(nullable = false)
    private String name;

    private String location;

    @Column(name = "max_temperature", nullable = false)
    private double maxTemperature;

    @Column(name = "max_vibration", nullable = false)
    private double maxVibration;

    @Column(name = "max_rpm", nullable = false)
    private double maxRpm;

    @Column(name = "alarm_active", nullable = false)
    private boolean alarmActive;

    @Column(name = "last_seen_at")
    private Instant lastSeenAt;

    @Column(name = "last_command_at")
    private Instant lastCommandAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public String serviceId() {
        return "device:" + deviceKey;
    }
}
