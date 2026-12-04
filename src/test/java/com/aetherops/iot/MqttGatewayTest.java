package com.aetherops.iot;

import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.net.ServerSocket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;

class MqttGatewayTest {

    @Test
    void retryDelayDoublesUpToTheMaximum() {
        assertThat(MqttGateway.nextRetryDelay(MqttGateway.INITIAL_RETRY_DELAY_SECONDS)).isEqualTo(10);
        assertThat(MqttGateway.nextRetryDelay(20)).isEqualTo(40);
        assertThat(MqttGateway.nextRetryDelay(40)).isEqualTo(MqttGateway.MAX_RETRY_DELAY_SECONDS);
        assertThat(MqttGateway.nextRetryDelay(MqttGateway.MAX_RETRY_DELAY_SECONDS))
                .isEqualTo(MqttGateway.MAX_RETRY_DELAY_SECONDS);
    }

    @Test
    void failedInitialConnectSchedulesRetryInsteadOfGivingUp() throws Exception {
        int closedPort;
        try (ServerSocket socket = new ServerSocket(0)) {
            closedPort = socket.getLocalPort();
        }
        MqttProperties properties = new MqttProperties();
        properties.setEnabled(true);
        properties.setHost("127.0.0.1");
        properties.setPort(closedPort);
        MqttGateway gateway = new MqttGateway(properties, mock(ApplicationEventPublisher.class));

        assertThatCode(gateway::connect).doesNotThrowAnyException();

        assertThat(gateway.isConnected()).isFalse();
        assertThat(gateway.hasPendingConnectRetry()).isTrue();
        gateway.shutdown();
        assertThat(gateway.hasPendingConnectRetry()).isFalse();
    }
}
