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
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

@Component
@RequiredArgsConstructor
@Slf4j
public class MqttGateway implements MqttCallbackExtended {

    static final long INITIAL_RETRY_DELAY_SECONDS = 5;
    static final long MAX_RETRY_DELAY_SECONDS = 60;

    private final MqttProperties properties;
    private final ApplicationEventPublisher events;

    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "mqtt-telemetry");
        t.setDaemon(true);
        return t;
    });

    private final ScheduledExecutorService connector = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "mqtt-connect");
        t.setDaemon(true);
        return t;
    });

    private volatile MqttClient client;
    private volatile MqttConnectOptions options;
    private volatile ScheduledFuture<?> pendingRetry;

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
        } catch (MqttException e) {
            log.error("Could not create MQTT client for {}: {}", properties.brokerUrl(), e.getMessage());
            return;
        }
        MqttConnectOptions connectOptions = new MqttConnectOptions();
        connectOptions.setAutomaticReconnect(true);
        connectOptions.setCleanSession(true);
        connectOptions.setConnectionTimeout(10);
        connectOptions.setKeepAliveInterval(30);
        if (properties.getUsername() != null && !properties.getUsername().isBlank()) {
            connectOptions.setUserName(properties.getUsername());
        }
        if (properties.getPassword() != null && !properties.getPassword().isBlank()) {
            connectOptions.setPassword(properties.getPassword().toCharArray());
        }
        options = connectOptions;
        tryConnect(INITIAL_RETRY_DELAY_SECONDS);
    }

    void tryConnect(long delaySeconds) {
        MqttClient current = client;
        if (current == null || connector.isShutdown()) {
            return;
        }
        try {
            current.connect(options);
            log.info("Connected to MQTT broker {}", properties.brokerUrl());
        } catch (MqttException e) {
            log.error("Could not connect to MQTT broker {}: {}, retrying in {}s",
                    properties.brokerUrl(), e.getMessage(), delaySeconds);
            try {
                pendingRetry = connector.schedule(() -> tryConnect(nextRetryDelay(delaySeconds)), delaySeconds, TimeUnit.SECONDS);
            } catch (RejectedExecutionException rejected) {
                log.debug("MQTT connect retry not scheduled, gateway is shutting down");
            }
        }
    }

    static long nextRetryDelay(long currentDelaySeconds) {
        return Math.min(currentDelaySeconds * 2, MAX_RETRY_DELAY_SECONDS);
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

    boolean hasPendingConnectRetry() {
        ScheduledFuture<?> retry = pendingRetry;
        return retry != null && !retry.isDone();
    }

    public boolean isConnected() {
        MqttClient current = client;
        return current != null && current.isConnected();
    }

    @PreDestroy
    public void shutdown() {
        ScheduledFuture<?> retry = pendingRetry;
        if (retry != null) {
            retry.cancel(false);
        }
        connector.shutdownNow();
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
