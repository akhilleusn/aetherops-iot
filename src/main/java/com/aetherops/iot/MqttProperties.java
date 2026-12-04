package com.aetherops.iot;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "app.mqtt")
public class MqttProperties {

    private boolean enabled = false;
    private String host = "localhost";
    private int port = 1883;
    private String username;
    private String password;
    private String clientId = "aetherops-backend";
    private String telemetryTopic = "$share/aetherops/factory/+/telemetry";
    private String commandTopicPattern = "factory/%s/commands";

    public String brokerUrl() {
        return "tcp://" + host + ":" + port;
    }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getHost() { return host; }
    public void setHost(String host) { this.host = host; }
    public int getPort() { return port; }
    public void setPort(int port) { this.port = port; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getClientId() { return clientId; }
    public void setClientId(String clientId) { this.clientId = clientId; }
    public String getTelemetryTopic() { return telemetryTopic; }
    public void setTelemetryTopic(String telemetryTopic) { this.telemetryTopic = telemetryTopic; }
    public String getCommandTopicPattern() { return commandTopicPattern; }
    public void setCommandTopicPattern(String commandTopicPattern) { this.commandTopicPattern = commandTopicPattern; }
}
