package com.aetherops.iot;

import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Component
@RequiredArgsConstructor
@Slf4j
public class MqttGateway implements MqttCallbackExtended {

    private final MqttProperties properties;
    private final ApplicationEventPublisher events;

    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "mqtt-telemetry");
        t.setDaemon(true);
        return t;
    });

    private volatile MqttClient client;

    @EventListener(ApplicationReadyEvent.class)
    public void connect() {
        if (!properties.isEnabled()) {
            log.info("MQTT disabled (app.mqtt.enabled=false), telemetry ingestion is off");
            return;
        }
        try {
            String clientId = properties.getClientId() + "-" + UUID.randomUUID().toString().substring(0, 8);
            client = new MqttClient(properties.brokerUrl(), clientId, new MemoryPersistence());
            client.setCallback(this);
            MqttConnectOptions options = new MqttConnectOptions();
            options.setAutomaticReconnect(true);
            options.setCleanSession(true);
            options.setConnectionTimeout(10);
            options.setKeepAliveInterval(30);
            if (properties.getUsername() != null && !properties.getUsername().isBlank()) {
                options.setUserName(properties.getUsername());
            }
            if (properties.getPassword() != null && !properties.getPassword().isBlank()) {
                options.setPassword(properties.getPassword().toCharArray());
            }
            client.connect(options);
            log.info("Connected to MQTT broker {}", properties.brokerUrl());
        } catch (MqttException e) {
            log.error("Could not connect to MQTT broker {}: {}", properties.brokerUrl(), e.getMessage());
        }
    }

    @Override
    public void connectComplete(boolean reconnect, String serverUri) {
        try {
            client.subscribe(properties.getTelemetryTopic(), 1);
            log.info("Subscribed to {} (reconnect={})", properties.getTelemetryTopic(), reconnect);
        } catch (MqttException e) {
            log.error("Could not subscribe to {}: {}", properties.getTelemetryTopic(), e.getMessage());
        }
    }

    @Override
    public void messageArrived(String topic, MqttMessage message) {
        String payload = new String(message.getPayload(), StandardCharsets.UTF_8);
        worker.submit(() -> {
            try {
                events.publishEvent(new TelemetryReceivedEvent(topic, payload));
            } catch (Exception e) {
                log.warn("Failed to process telemetry from topic={}: {}", topic, e.getMessage());
            }
        });
    }

    @Override
    public void connectionLost(Throwable cause) {
        log.warn("MQTT connection lost: {}", cause != null ? cause.getMessage() : "unknown");
    }

    @Override
    public void deliveryComplete(IMqttDeliveryToken token) {
    }

    public boolean publish(String topic, String payload) {
        MqttClient current = client;
        if (current == null || !current.isConnected()) {
            log.warn("MQTT not connected, dropping message to {}", topic);
            return false;
        }
        try {
            MqttMessage message = new MqttMessage(payload.getBytes(StandardCharsets.UTF_8));
            message.setQos(1);
            current.publish(topic, message);
            return true;
        } catch (MqttException e) {
            log.warn("Failed to publish to {}: {}", topic, e.getMessage());
            return false;
        }
    }

    public boolean isConnected() {
        MqttClient current = client;
        return current != null && current.isConnected();
    }

    @PreDestroy
    public void shutdown() {
        worker.shutdown();
        MqttClient current = client;
        if (current == null) {
            return;
        }
        try {
            if (current.isConnected()) {
                current.disconnect();
            }
            current.close();
        } catch (MqttException e) {
            log.debug("Error closing MQTT client: {}", e.getMessage());
        }
    }
}
