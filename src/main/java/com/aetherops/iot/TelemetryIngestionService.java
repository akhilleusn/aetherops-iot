package com.aetherops.iot;

import com.aetherops.tenant.TenantContext;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class TelemetryIngestionService {

    private final IotDeviceRepository deviceRepository;
    private final TelemetryProcessor processor;
    private final DeviceCommandService commandService;
    private final ObjectMapper objectMapper;

    @EventListener
    public void onTelemetry(TelemetryReceivedEvent event) {
        onMessage(event.topic(), event.payload());
    }

    public void onMessage(String topic, String payload) {
        String deviceKey = deviceKeyFromTopic(topic);
        if (deviceKey == null) {
            log.warn("Ignoring message on unexpected topic {}", topic);
            return;
        }

        TelemetryMessage message;
        try {
            message = objectMapper.readValue(payload, TelemetryMessage.class);
        } catch (JsonProcessingException e) {
            log.warn("Ignoring malformed telemetry from device={}: {}", deviceKey, e.getOriginalMessage());
            return;
        }

        Optional<IotDevice> device = deviceRepository.findByDeviceKey(deviceKey);
        if (device.isEmpty()) {
            log.warn("Telemetry from unregistered device={}, register it via the devices API first", deviceKey);
            return;
        }

        TenantContext.set(device.get().getTenantId());
        try {
            processor.process(device.get().getId(), message)
                    .ifPresent(command -> commandService.publish(deviceKey, command));
        } finally {
            TenantContext.clear();
        }
    }

    static String deviceKeyFromTopic(String topic) {
        if (topic == null) {
            return null;
        }
        String[] parts = topic.split("/");
        if (parts.length != 3 || !"factory".equals(parts[0]) || !"telemetry".equals(parts[2]) || parts[1].isBlank()) {
            return null;
        }
        return parts[1];
    }
}
