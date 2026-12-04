package com.aetherops.iot;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import com.google.cloud.storage.StorageOptions;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

@Service
@Slf4j
public class TelemetryArchiveService {

    private static final DateTimeFormatter PATH_FORMAT = DateTimeFormatter.ofPattern("yyyy/MM/dd/HHmmss");

    private final ConcurrentLinkedQueue<String> buffer = new ConcurrentLinkedQueue<>();
    private final AtomicInteger size = new AtomicInteger();
    private final ObjectMapper objectMapper;
    private final boolean enabled;
    private final String bucket;
    private final int maxBuffered;
    private volatile Storage storage;

    public TelemetryArchiveService(ObjectMapper objectMapper,
                                   @Value("${app.iot.archive.enabled:false}") boolean enabled,
                                   @Value("${app.iot.archive.bucket:}") String bucket,
                                   @Value("${app.iot.archive.max-buffered:50000}") int maxBuffered) {
        this.objectMapper = objectMapper;
        this.enabled = enabled && bucket != null && !bucket.isBlank();
        this.bucket = bucket;
        this.maxBuffered = maxBuffered;
    }

    public void enqueue(IotDevice device, TelemetryReading reading) {
        if (!enabled) {
            return;
        }
        if (size.get() >= maxBuffered) {
            log.warn("Telemetry archive buffer full ({}), dropping reading for device={}", maxBuffered, device.getDeviceKey());
            return;
        }
        Map<String, Object> line = new LinkedHashMap<>();
        line.put("tenantId", reading.getTenantId());
        line.put("deviceKey", device.getDeviceKey());
        line.put("temperature", reading.getTemperature());
        line.put("vibration", reading.getVibration());
        line.put("rpm", reading.getRpm());
        line.put("recordedAt", reading.getRecordedAt().toString());
        try {
            buffer.add(objectMapper.writeValueAsString(line));
            size.incrementAndGet();
        } catch (Exception e) {
            log.warn("Could not serialise reading for archive: {}", e.getMessage());
        }
    }

    @Scheduled(fixedDelayString = "${app.iot.archive.flush-interval-ms:60000}")
    public void flush() {
        if (!enabled || buffer.isEmpty()) {
            return;
        }
        List<String> lines = new ArrayList<>();
        String line;
        while ((line = buffer.poll()) != null) {
            lines.add(line);
            size.decrementAndGet();
        }
        String objectName = "telemetry/" + ZonedDateTime.now(ZoneOffset.UTC).format(PATH_FORMAT)
                + "-" + UUID.randomUUID().toString().substring(0, 8) + ".jsonl";
        try {
            BlobInfo blob = BlobInfo.newBuilder(BlobId.of(bucket, objectName))
                    .setContentType("application/x-ndjson")
                    .build();
            storage().create(blob, String.join("\n", lines).getBytes(StandardCharsets.UTF_8));
            log.info("Archived {} telemetry readings to gs://{}/{}", lines.size(), bucket, objectName);
        } catch (Exception e) {
            log.error("Failed to archive {} telemetry readings to gs://{}: {}", lines.size(), bucket, e.getMessage());
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    private Storage storage() {
        Storage current = storage;
        if (current == null) {
            synchronized (this) {
                if (storage == null) {
                    storage = StorageOptions.getDefaultInstance().getService();
                }
                current = storage;
            }
        }
        return current;
    }
}
