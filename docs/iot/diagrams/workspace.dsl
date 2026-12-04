workspace "AetherOps Industrial" "Predictive maintenance for small factories" {

    model {
        manager = person "Plant manager" "Registers machines, sets safe limits, reviews history"
        engineer = person "Maintenance engineer" "Gets paged, investigates and resolves incidents"
        machine = softwareSystem "Factory machine" "Press, pump or motor with temperature, vibration and RPM sensors (device simulator)" "External"
        twilio = softwareSystem "Twilio / push" "SMS and push paging" "External"
        slack = softwareSystem "Slack" "Incident notifications" "External"
        anthropic = softwareSystem "Anthropic API" "AI root cause analysis" "External"

        aetherops = softwareSystem "AetherOps Industrial" "Collects telemetry, detects unsafe conditions, opens incidents and sends protective commands" {
            broker = container "EMQX MQTT broker" "Authenticates devices, routes factory/{id}/telemetry and factory/{id}/commands" "EMQX 6, Docker on Compute Engine"
            backend = container "AetherOps backend" "MQTT subscriber, threshold rules, incident pipeline, REST API" "Java 17, Spring Boot 3, Cloud Run"
            database = container "PostgreSQL" "Devices, telemetry, commands, incidents, row-level security per tenant" "Cloud SQL" "Database"
            cache = container "Redis" "Rate limiting, login lockout" "Memorystore" "Database"
            archive = container "Telemetry archive" "Raw telemetry as batched JSON Lines" "Cloud Storage" "Database"
        }

        machine -> broker "Publishes telemetry, subscribes to commands" "MQTT 1883"
        backend -> broker "Subscribes to telemetry, publishes commands" "MQTT 1883"
        manager -> backend "Manages devices and thresholds" "HTTPS / REST"
        engineer -> backend "Views and resolves incidents" "HTTPS"
        backend -> database "Reads and writes" "JDBC"
        backend -> cache "Uses" "RESP"
        backend -> archive "Uploads batches every minute" "HTTPS"
        backend -> twilio "Pages on-call engineer"
        backend -> slack "Posts alerts"
        backend -> anthropic "Requests root cause analysis" "HTTPS"
    }

    views {
        systemContext aetherops "SystemContext" {
            include *
            autoLayout
        }

        container aetherops "Containers" {
            include *
            autoLayout
        }

        styles {
            element "Person" {
                shape Person
                background #08427b
                color #ffffff
            }
            element "Software System" {
                background #1168bd
                color #ffffff
            }
            element "External" {
                background #999999
                color #ffffff
            }
            element "Container" {
                background #438dd5
                color #ffffff
            }
            element "Database" {
                shape Cylinder
            }
        }
    }
}
