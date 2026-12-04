package com.aetherops.iot;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class DeviceCommandService {

    private final MqttGateway gateway;
    private final MqttProperties properties;
    private final ObjectMapper objectMapper;

    public boolean publish(String deviceKey, DeviceCommand command) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("commandId", command.getId());
        body.put("command", command.getCommand().name());
        body.put("reason", command.getReason());
        body.put("issuedAt", command.getSentAt().toString());
        try {
            String topic = String.format(properties.getCommandTopicPattern(), deviceKey);
            boolean sent = gateway.publish(topic, objectMapper.writeValueAsString(body));
            if (sent) {
                log.info("Sent {} to device={} reason=\"{}\"", command.getCommand(), deviceKey, command.getReason());
            }
            return sent;
        } catch (JsonProcessingException e) {
            log.warn("Could not serialise command for device={}: {}", deviceKey, e.getMessage());
            return false;
        }
    }
}
