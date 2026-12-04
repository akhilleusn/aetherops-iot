# AetherOps Industrial: C4 architecture

## Level 1: System context

![System context diagram](images/c4-context.png)

## Level 2: Containers

![Container diagram](images/c4-container.png)

Diagram sources (Graphviz): `docs/iot/diagrams/`. Rebuild with `dot -Tpng -Gdpi=150 c4-container.dot -o ../images/c4-container.png`.

## Data flow for one overheating event

1. The machine publishes `{"temperature": 95.2, ...}` to `factory/press-01/telemetry`.
2. EMQX checks the device's username and password and forwards the message to the backend.
3. The backend finds `press-01` in `iot_devices`, sets the tenant context and stores the reading in `iot_telemetry`.
4. The reading is compared with the machine's limits. 95.2 > 90.0 opens a HIGH incident through the existing alert pipeline, which pages the on-call engineer and posts to Slack.
5. The backend publishes `REDUCE_SPEED` to `factory/press-01/commands`, and the machine slows down.
6. If the temperature keeps rising past 120% of the limit, the incident becomes CRITICAL and the machine gets `SHUTDOWN`.
7. When all readings are back within limits, the incident resolves automatically and the machine gets `RESUME`.
8. Every minute, buffered readings are written to Cloud Storage for long-term analysis.
