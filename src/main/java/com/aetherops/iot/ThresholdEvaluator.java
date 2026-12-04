package com.aetherops.iot;

import com.aetherops.incident.model.IncidentSeverity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ThresholdEvaluator {

    static final double CRITICAL_FACTOR = 1.2;

    private ThresholdEvaluator() {}

    public record Evaluation(List<String> breaches, IncidentSeverity severity) {
        public boolean breached() {
            return !breaches.isEmpty();
        }

        public DeviceCommand.Type command() {
            return severity == IncidentSeverity.CRITICAL ? DeviceCommand.Type.SHUTDOWN : DeviceCommand.Type.REDUCE_SPEED;
        }
    }

    public static Evaluation evaluate(IotDevice device, TelemetryMessage reading) {
        List<String> breaches = new ArrayList<>();
        boolean critical = false;
        critical |= check("temperature", reading.temperature(), device.getMaxTemperature(), breaches);
        critical |= check("vibration", reading.vibration(), device.getMaxVibration(), breaches);
        critical |= check("rpm", reading.rpm(), device.getMaxRpm(), breaches);
        IncidentSeverity severity = breaches.isEmpty() ? null
                : critical ? IncidentSeverity.CRITICAL : IncidentSeverity.HIGH;
        return new Evaluation(breaches, severity);
    }

    private static boolean check(String metric, double value, double max, List<String> breaches) {
        if (value <= max) {
            return false;
        }
        breaches.add(String.format(Locale.ROOT, "%s %.1f > %.1f", metric, value, max));
        return value >= max * CRITICAL_FACTOR;
    }
}
