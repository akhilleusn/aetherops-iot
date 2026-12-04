package com.aetherops.iot;

import java.time.Instant;

public record TelemetryMessage(
        String deviceId,
        double temperature,
        double vibration,
        double rpm,
        Instant timestamp
) {}
