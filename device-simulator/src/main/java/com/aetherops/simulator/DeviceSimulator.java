package com.aetherops.simulator;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

public class DeviceSimulator {

    enum Mode { NORMAL, REDUCED, SHUTDOWN }

    private static final double NORMAL_TEMPERATURE = 70.0;
    private static final double NORMAL_VIBRATION = 3.0;
    private static final double NORMAL_RPM = 1500.0;
    private static final double REDUCED_RPM = 1000.0;
    private static final double AMBIENT_TEMPERATURE = 25.0;

    private final ObjectMapper mapper = new ObjectMapper();
    private final Random random = new Random();
    private final String deviceId;
    private final int intervalSeconds;
    private final int faultAfterSeconds;
    private final boolean faultRepeats;

    private volatile Mode mode = Mode.NORMAL;
    private volatile boolean faultActive = false;
    private volatile long normalSince = System.currentTimeMillis();
    private double temperature = NORMAL_TEMPERATURE;
    private double vibration = NORMAL_VIBRATION;
    private double rpm = NORMAL_RPM;

    DeviceSimulator(String deviceId, int intervalSeconds, int faultAfterSeconds, boolean faultRepeats) {
        this.deviceId = deviceId;
        this.intervalSeconds = intervalSeconds;
        this.faultAfterSeconds = faultAfterSeconds;
        this.faultRepeats = faultRepeats;
    }

    public static void main(String[] args) throws Exception {
        String host = env("APP_MQTT_HOST", "localhost");
        String port = env("APP_MQTT_PORT", "1883");
        String username = env("APP_MQTT_USERNAME", "");
        String password = env("APP_MQTT_PASSWORD", "");
        String deviceId = env("SIM_DEVICE_ID", "press-01");
        int interval = Integer.parseInt(env("SIM_INTERVAL_SECONDS", "2"));
        int faultAfter = Integer.parseInt(env("SIM_FAULT_AFTER_SECONDS", "30"));
        boolean repeat = Boolean.parseBoolean(env("SIM_FAULT_REPEAT", "true"));

        DeviceSimulator simulator = new DeviceSimulator(deviceId, interval, faultAfter, repeat);
        simulator.run("tcp://" + host + ":" + port, username, password);
    }

    void run(String brokerUrl, String username, String password) throws Exception {
        MqttClient client = new MqttClient(brokerUrl, "sim-" + deviceId + "-" + System.currentTimeMillis(), new MemoryPersistence());
        MqttConnectOptions options = new MqttConnectOptions();
        options.setAutomaticReconnect(true);
        options.setCleanSession(true);
        options.setConnectionTimeout(10);
        if (!username.isBlank()) {
            options.setUserName(username);
        }
        if (!password.isBlank()) {
            options.setPassword(password.toCharArray());
        }

        client.connect(options);
        String telemetryTopic = "factory/" + deviceId + "/telemetry";
        String commandTopic = "factory/" + deviceId + "/commands";
        client.subscribe(commandTopic, 1, (topic, message) -> onCommand(new String(message.getPayload(), StandardCharsets.UTF_8)));

        System.out.printf("Device %s connected to %s%n", deviceId, brokerUrl);
        System.out.printf("Publishing to %s every %ds, listening on %s%n", telemetryTopic, intervalSeconds, commandTopic);
        if (faultAfterSeconds >= 0) {
            System.out.printf("Overheating fault starts after %ds of normal running%n", faultAfterSeconds);
        }

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                if (client.isConnected()) {
                    client.disconnect();
                }
            } catch (MqttException ignored) {
            }
        }));

        while (true) {
            step();
            String payload = mapper.writeValueAsString(snapshot());
            if (client.isConnected()) {
                try {
                    client.publish(telemetryTopic, new MqttMessage(payload.getBytes(StandardCharsets.UTF_8)));
                    System.out.printf("[%s] %-8s temp=%6.1f vib=%5.2f rpm=%7.1f%s%n",
                            Instant.now(), mode, temperature, vibration, rpm, faultActive ? "  (fault)" : "");
                } catch (MqttException e) {
                    System.out.println("Publish failed (" + e.getMessage() + "), waiting to reconnect...");
                }
            } else {
                System.out.println("Broker not reachable, waiting to reconnect...");
            }
            Thread.sleep(intervalSeconds * 1000L);
        }
    }

    synchronized void step() {
        if (mode == Mode.NORMAL && !faultActive && faultAfterSeconds >= 0
                && System.currentTimeMillis() - normalSince >= faultAfterSeconds * 1000L) {
            faultActive = true;
            System.out.println(">>> Fault injected: bearing overheating");
        }

        switch (mode) {
            case NORMAL -> {
                rpm = approach(rpm, NORMAL_RPM, 100) + noise(15);
                if (faultActive) {
                    temperature += 1.5 + noise(0.3);
                    vibration += 0.15 + noise(0.05);
                } else {
                    temperature = approach(temperature, NORMAL_TEMPERATURE, 2) + noise(0.5);
                    vibration = approach(vibration, NORMAL_VIBRATION, 0.3) + noise(0.1);
                }
            }
            case REDUCED -> {
                rpm = approach(rpm, REDUCED_RPM, 150) + noise(10);
                temperature += (faultActive ? 0.6 : -1.0) + noise(0.2);
                vibration = approach(vibration, NORMAL_VIBRATION * 0.8, 0.2) + noise(0.05);
            }
            case SHUTDOWN -> {
                rpm = approach(rpm, 0, 400);
                temperature = approach(temperature, AMBIENT_TEMPERATURE, 3);
                vibration = approach(vibration, 0.1, 0.8);
            }
        }
        temperature = Math.max(AMBIENT_TEMPERATURE - 5, temperature);
        vibration = Math.max(0, vibration);
        rpm = Math.max(0, rpm);
    }

    synchronized void onCommand(String json) {
        try {
            JsonNode node = mapper.readTree(json);
            String command = node.path("command").asText();
            String reason = node.path("reason").asText("");
            System.out.printf("<<< Command received: %s (%s)%n", command, reason);
            switch (command) {
                case "REDUCE_SPEED" -> mode = Mode.REDUCED;
                case "SHUTDOWN" -> {
                    mode = Mode.SHUTDOWN;
                    faultActive = false;
                }
                case "RESUME" -> {
                    mode = Mode.NORMAL;
                    faultActive = false;
                    normalSince = faultRepeats ? System.currentTimeMillis() : Long.MAX_VALUE / 2;
                }
                default -> System.out.println("Unknown command, ignored");
            }
        } catch (Exception e) {
            System.out.println("Ignoring malformed command: " + e.getMessage());
        }
    }

    synchronized Map<String, Object> snapshot() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("deviceId", deviceId);
        m.put("temperature", round(temperature));
        m.put("vibration", round(vibration));
        m.put("rpm", round(rpm));
        m.put("timestamp", Instant.now().toString());
        return m;
    }

    Mode mode() {
        return mode;
    }

    double temperature() {
        return temperature;
    }

    private static double approach(double value, double target, double maxStep) {
        double diff = target - value;
        return Math.abs(diff) <= maxStep ? target : value + Math.signum(diff) * maxStep;
    }

    private double noise(double amplitude) {
        return (random.nextDouble() * 2 - 1) * amplitude;
    }

    private static double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
