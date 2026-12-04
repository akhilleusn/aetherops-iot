package com.aetherops.iot;

import com.aetherops.common.response.ApiResponse;
import com.aetherops.iot.IotDtos.*;
import com.aetherops.tenant.TenantContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/devices")
@RequiredArgsConstructor
@Tag(name = "IoT Devices", description = "Factory machines, their safety thresholds, telemetry and commands")
public class IotDeviceController {

    private final IotDeviceService deviceService;
    private final MqttGateway gateway;
    private final TelemetryArchiveService archiveService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER','ADMIN')")
    @Operation(summary = "Register a machine so its MQTT telemetry is accepted")
    public ApiResponse<DeviceResponse> register(@PathVariable UUID tenantId,
                                                @Valid @RequestBody RegisterDeviceRequest request) {
        TenantContext.requireOwn(tenantId);
        return ApiResponse.success(deviceService.register(tenantId, request));
    }

    @GetMapping
    @Operation(summary = "List registered machines with their alarm state")
    public ApiResponse<List<DeviceResponse>> list(@PathVariable UUID tenantId) {
        TenantContext.requireOwn(tenantId);
        return ApiResponse.success(deviceService.list(tenantId));
    }

    @GetMapping("/status")
    @Operation(summary = "Broker connection and archive status")
    public ApiResponse<Map<String, Object>> status(@PathVariable UUID tenantId) {
        TenantContext.requireOwn(tenantId);
        return ApiResponse.success(Map.of(
                "mqttConnected", gateway.isConnected(),
                "archiveEnabled", archiveService.isEnabled()));
    }

    @GetMapping("/{deviceId}")
    @Operation(summary = "Get one machine")
    public ApiResponse<DeviceResponse> get(@PathVariable UUID tenantId, @PathVariable UUID deviceId) {
        TenantContext.requireOwn(tenantId);
        return ApiResponse.success(deviceService.get(tenantId, deviceId));
    }

    @PutMapping("/{deviceId}/thresholds")
    @PreAuthorize("hasAnyRole('OWNER','ADMIN')")
    @Operation(summary = "Change a machine's safe operating limits")
    public ApiResponse<DeviceResponse> updateThresholds(@PathVariable UUID tenantId, @PathVariable UUID deviceId,
                                                        @Valid @RequestBody UpdateThresholdsRequest request) {
        TenantContext.requireOwn(tenantId);
        return ApiResponse.success(deviceService.updateThresholds(tenantId, deviceId, request));
    }

    @GetMapping("/{deviceId}/telemetry")
    @Operation(summary = "Latest telemetry readings for a machine, newest first")
    public ApiResponse<List<TelemetryResponse>> telemetry(@PathVariable UUID tenantId, @PathVariable UUID deviceId,
                                                          @RequestParam(defaultValue = "100") int limit) {
        TenantContext.requireOwn(tenantId);
        return ApiResponse.success(deviceService.telemetry(tenantId, deviceId, limit));
    }

    @GetMapping("/{deviceId}/commands")
    @Operation(summary = "Commands sent to a machine, newest first")
    public ApiResponse<List<CommandResponse>> commands(@PathVariable UUID tenantId, @PathVariable UUID deviceId,
                                                       @RequestParam(defaultValue = "50") int limit) {
        TenantContext.requireOwn(tenantId);
        return ApiResponse.success(deviceService.commands(tenantId, deviceId, limit));
    }

    @PostMapping("/{deviceId}/commands")
    @PreAuthorize("hasAnyRole('OWNER','ADMIN')")
    @Operation(summary = "Send a command to a machine over MQTT")
    public ApiResponse<CommandResponse> sendCommand(@PathVariable UUID tenantId, @PathVariable UUID deviceId,
                                                    @Valid @RequestBody SendCommandRequest request) {
        TenantContext.requireOwn(tenantId);
        return ApiResponse.success(deviceService.sendCommand(tenantId, deviceId, request));
    }
}
