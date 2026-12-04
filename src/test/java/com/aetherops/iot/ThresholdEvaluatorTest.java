package com.aetherops.iot;

import com.aetherops.incident.model.IncidentSeverity;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class ThresholdEvaluatorTest {

    private final IotDevice device = IotDevice.builder()
            .deviceKey("press-01")
            .name("Press 01")
            .maxTemperature(90)
            .maxVibration(7)
            .maxRpm(1800)
            .build();

    private TelemetryMessage reading(double temperature, double vibration, double rpm) {
        return new TelemetryMessage("press-01", temperature, vibration, rpm, Instant.now());
    }

    @Test
    void readingsWithinLimitsAreNotBreaches() {
        ThresholdEvaluator.Evaluation result = ThresholdEvaluator.evaluate(device, reading(90, 7, 1800));

        assertThat(result.breached()).isFalse();
        assertThat(result.severity()).isNull();
    }

    @Test
    void smallOverrunIsHighAndAsksToReduceSpeed() {
        ThresholdEvaluator.Evaluation result = ThresholdEvaluator.evaluate(device, reading(95, 3, 1500));

        assertThat(result.breaches()).containsExactly("temperature 95.0 > 90.0");
        assertThat(result.severity()).isEqualTo(IncidentSeverity.HIGH);
        assertThat(result.command()).isEqualTo(DeviceCommand.Type.REDUCE_SPEED);
    }

    @Test
    void overrunOfTwentyPercentIsCriticalAndShutsDown() {
        ThresholdEvaluator.Evaluation result = ThresholdEvaluator.evaluate(device, reading(108, 3, 1500));

        assertThat(result.severity()).isEqualTo(IncidentSeverity.CRITICAL);
        assertThat(result.command()).isEqualTo(DeviceCommand.Type.SHUTDOWN);
    }

    @Test
    void oneCriticalMetricMakesTheWholeReadingCritical() {
        ThresholdEvaluator.Evaluation result = ThresholdEvaluator.evaluate(device, reading(92, 9, 1500));

        assertThat(result.breaches()).hasSize(2);
        assertThat(result.severity()).isEqualTo(IncidentSeverity.CRITICAL);
    }
}
