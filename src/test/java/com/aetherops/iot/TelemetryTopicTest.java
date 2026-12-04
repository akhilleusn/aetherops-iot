package com.aetherops.iot;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TelemetryTopicTest {

    @Test
    void extractsDeviceKeyFromTelemetryTopic() {
        assertThat(TelemetryIngestionService.deviceKeyFromTopic("factory/press-01/telemetry")).isEqualTo("press-01");
    }

    @Test
    void rejectsTopicsOutsideTheTelemetryPattern() {
        assertThat(TelemetryIngestionService.deviceKeyFromTopic("factory/press-01/commands")).isNull();
        assertThat(TelemetryIngestionService.deviceKeyFromTopic("other/press-01/telemetry")).isNull();
        assertThat(TelemetryIngestionService.deviceKeyFromTopic("factory/a/b/telemetry")).isNull();
        assertThat(TelemetryIngestionService.deviceKeyFromTopic(null)).isNull();
    }
}
