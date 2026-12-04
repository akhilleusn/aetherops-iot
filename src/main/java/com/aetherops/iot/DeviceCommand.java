package com.aetherops.iot;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "iot_device_commands")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeviceCommand {

    public enum Type { REDUCE_SPEED, SHUTDOWN, RESUME }

    public enum Source { AUTOMATIC, MANUAL }

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "device_id", nullable = false)
    private UUID deviceId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private Type command;

    @Column(length = 500)
    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Source source;

    @Column(name = "sent_at", nullable = false)
    private Instant sentAt;
}
