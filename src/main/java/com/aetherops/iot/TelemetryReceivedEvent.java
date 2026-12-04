package com.aetherops.iot;

public record TelemetryReceivedEvent(String topic, String payload) {}
