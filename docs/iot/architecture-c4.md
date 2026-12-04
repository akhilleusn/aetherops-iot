# AetherOps Industrial: C4 architecture

## Level 1: System context

```mermaid
C4Context
    title System context: AetherOps Industrial

    Person(engineer, "On-call maintenance engineer", "Gets paged, investigates and resolves machine incidents")
    Person(manager, "Plant manager", "Registers machines, sets safe limits, reviews history")
    System_Ext(machine, "Factory machine", "Press, pump or motor with temperature, vibration and RPM sensors")

    System(aetherops, "AetherOps Industrial", "Collects machine telemetry, detects unsafe conditions, opens incidents and sends protective commands")

    System_Ext(twilio, "Twilio / push", "SMS and push paging")
    System_Ext(slack, "Slack", "Incident notifications")
    System_Ext(anthropic, "Anthropic API", "AI root cause analysis")

    Rel(machine, aetherops, "Publishes telemetry, receives commands", "MQTT")
    Rel(manager, aetherops, "Manages devices and thresholds", "HTTPS / REST")
    Rel(engineer, aetherops, "Views and resolves incidents", "HTTPS / dashboard")
    Rel(aetherops, twilio, "Pages on-call engineer")
    Rel(aetherops, slack, "Posts incident alerts")
    Rel(aetherops, anthropic, "Requests root cause analysis")
```

## Level 2: Containers

```mermaid
C4Container
    title Containers: AetherOps Industrial on Google Cloud

    System_Ext(machine, "Factory machine / device simulator", "Java, Eclipse Paho")
    Person(user, "Engineer / plant manager")

    System_Boundary(gcp, "Google Cloud (europe-central2)") {
        Container(broker, "EMQX MQTT broker", "EMQX 6 in Docker on Compute Engine e2-small", "Authenticates devices, routes factory/{id}/telemetry and factory/{id}/commands")
        Container(api, "AetherOps backend", "Java 17, Spring Boot 3, Cloud Run", "MQTT subscriber, threshold evaluation, incident pipeline, REST API")
        ContainerDb(db, "PostgreSQL", "Cloud SQL", "Devices, telemetry, commands, incidents, with row-level security per tenant")
        ContainerDb(redis, "Redis", "Memorystore", "Rate limiting and login lockout")
        ContainerDb(gcs, "Telemetry archive", "Cloud Storage", "Raw telemetry as batched JSON Lines files")
    }

    Rel(machine, broker, "Publishes telemetry, subscribes to commands", "MQTT 1883")
    Rel(api, broker, "Subscribes to telemetry, publishes commands", "MQTT 1883")
    Rel(user, api, "Uses dashboard and REST API", "HTTPS")
    Rel(api, db, "Reads and writes", "JDBC")
    Rel(api, redis, "Uses", "RESP")
    Rel(api, gcs, "Uploads batched telemetry every minute", "HTTPS")
```

## Data flow for one overheating event

1. The machine publishes `{"temperature": 95.2, ...}` to `factory/press-01/telemetry`.
2. EMQX checks the device's username and password and forwards the message to the backend.
3. The backend finds `press-01` in `iot_devices`, sets the tenant context and stores the reading in `iot_telemetry`.
4. The reading is compared with the machine's limits. 95.2 > 90.0 opens a HIGH incident through the existing alert pipeline, which pages the on-call engineer and posts to Slack.
5. The backend publishes `REDUCE_SPEED` to `factory/press-01/commands`, and the machine slows down.
6. If the temperature keeps rising past 120% of the limit, the incident becomes CRITICAL and the machine gets `SHUTDOWN`.
7. When all readings are back within limits, the incident resolves automatically and the machine gets `RESUME`.
8. Every minute, buffered readings are written to Cloud Storage for long-term analysis.
