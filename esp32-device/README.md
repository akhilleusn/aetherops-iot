# ESP32 device (Wokwi)

The same factory machine as `device-simulator/`, but on an ESP32. It runs in the [Wokwi](https://wokwi.com) simulator, so no hardware is needed, and the same code can be flashed to a real ESP32 DevKit C.

## Hardware

| Part | Pin | Role |
|---|---|---|
| Potentiometer "Temperature" | GPIO 34 | Temperature sensor, 20 to 130 °C |
| Potentiometer "Vibration" | GPIO 35 | Vibration sensor, 0 to 15 mm/s |
| Green LED | GPIO 25 | Machine running normally |
| Yellow LED | GPIO 26 | Speed reduced |
| Red LED | GPIO 27 | Machine shut down |
| LCD 16x2 (I2C) | SDA 21, SCL 22 | Shows temperature, vibration, mode and RPM |

RPM is not a sensor: the firmware sets it from the current mode (1500 normal, 1000 reduced, 0 shut down).

## MQTT

Same topics and payloads as the Java simulator, so the backend needs no changes:

- publishes every 2 s to `factory/press-01/telemetry`: `{"deviceId","temperature","vibration","rpm","timestamp"}`
- subscribes to `factory/press-01/commands` and reacts to `REDUCE_SPEED`, `SHUTDOWN` and `RESUME`

## Run it on Wokwi

1. Create a new ESP32 project on wokwi.com.
2. Copy `sketch.ino` and `diagram.json` into it, and add the libraries from `libraries.txt` in the Library Manager.
3. Set `MQTT_USERNAME` and `MQTT_PASSWORD` at the top of `sketch.ino` (the EMQX user for devices). Don't commit real credentials.
4. Press play. Wokwi's virtual Wi-Fi (`Wokwi-GUEST`) has internet access, so the ESP32 reaches the EMQX broker on Google Cloud.
5. Turn the temperature knob above the machine's limit (90 °C for `press-01`). The backend opens an incident and sends `REDUCE_SPEED`: the yellow LED turns on and RPM drops. Above 108 °C it sends `SHUTDOWN` (red LED). Turn the knob back down and the machine gets `RESUME`.
