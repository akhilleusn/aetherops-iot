#include <WiFi.h>
#include <PubSubClient.h>
#include <ArduinoJson.h>
#include <LiquidCrystal_I2C.h>
#include <time.h>

const char* WIFI_SSID = "Wokwi-GUEST";
const char* WIFI_PASSWORD = "";

const char* MQTT_HOST = "34.118.7.250";
const int MQTT_PORT = 1883;
const char* MQTT_USERNAME = "CHANGE_ME";
const char* MQTT_PASSWORD = "CHANGE_ME";

const char* DEVICE_ID = "press-01";
const unsigned long PUBLISH_INTERVAL_MS = 2000;

const int PIN_TEMPERATURE = 34;
const int PIN_VIBRATION = 35;
const int PIN_LED_RUNNING = 25;
const int PIN_LED_REDUCED = 26;
const int PIN_LED_SHUTDOWN = 27;

const float NORMAL_RPM = 1500.0;
const float REDUCED_RPM = 1000.0;

enum Mode { RUNNING, REDUCED, SHUTDOWN };

WiFiClient wifiClient;
PubSubClient mqtt(wifiClient);
LiquidCrystal_I2C lcd(0x27, 16, 2);

Mode mode = RUNNING;
float rpm = NORMAL_RPM;
unsigned long lastPublish = 0;
String telemetryTopic;
String commandTopic;

const char* modeName(Mode m) {
  switch (m) {
    case REDUCED: return "REDUCED";
    case SHUTDOWN: return "SHUTDOWN";
    default: return "RUNNING";
  }
}

void showMode() {
  digitalWrite(PIN_LED_RUNNING, mode == RUNNING);
  digitalWrite(PIN_LED_REDUCED, mode == REDUCED);
  digitalWrite(PIN_LED_SHUTDOWN, mode == SHUTDOWN);
}

float readTemperature() {
  return 20.0 + analogRead(PIN_TEMPERATURE) * 110.0 / 4095.0;
}

float readVibration() {
  return analogRead(PIN_VIBRATION) * 15.0 / 4095.0;
}

float approach(float value, float target, float maxStep) {
  float diff = target - value;
  if (fabs(diff) <= maxStep) return target;
  return value + (diff > 0 ? maxStep : -maxStep);
}

void onCommand(char* topic, byte* payload, unsigned int length) {
  JsonDocument doc;
  if (deserializeJson(doc, payload, length)) {
    Serial.println("Ignoring malformed command");
    return;
  }
  String command = doc["command"] | "";
  String reason = doc["reason"] | "";
  Serial.printf("<<< Command received: %s (%s)\n", command.c_str(), reason.c_str());

  if (command == "REDUCE_SPEED") mode = REDUCED;
  else if (command == "SHUTDOWN") mode = SHUTDOWN;
  else if (command == "RESUME") mode = RUNNING;
  else Serial.println("Unknown command, ignored");
  showMode();
}

void connectWifi() {
  Serial.print("Connecting to WiFi");
  WiFi.begin(WIFI_SSID, WIFI_PASSWORD, 6);
  while (WiFi.status() != WL_CONNECTED) {
    delay(250);
    Serial.print(".");
  }
  Serial.printf("\nWiFi connected, IP %s\n", WiFi.localIP().toString().c_str());
  configTime(0, 0, "pool.ntp.org");
}

void connectMqtt() {
  while (!mqtt.connected()) {
    String clientId = String("esp32-") + DEVICE_ID + "-" + String(random(0xffff), HEX);
    Serial.printf("Connecting to MQTT broker %s:%d ... ", MQTT_HOST, MQTT_PORT);
    if (mqtt.connect(clientId.c_str(), MQTT_USERNAME, MQTT_PASSWORD)) {
      Serial.println("connected");
      mqtt.subscribe(commandTopic.c_str(), 1);
      Serial.printf("Publishing to %s, listening on %s\n", telemetryTopic.c_str(), commandTopic.c_str());
    } else {
      Serial.printf("failed (state %d), retrying in 3s\n", mqtt.state());
      delay(3000);
    }
  }
}

String isoTimestamp() {
  struct tm t;
  if (!getLocalTime(&t, 10)) return "";
  char buf[25];
  strftime(buf, sizeof(buf), "%Y-%m-%dT%H:%M:%SZ", &t);
  return String(buf);
}

void publishTelemetry() {
  float temperature = readTemperature();
  float vibration = readVibration();
  float targetRpm = mode == RUNNING ? NORMAL_RPM : mode == REDUCED ? REDUCED_RPM : 0;
  rpm = approach(rpm, targetRpm, 200) + (mode == SHUTDOWN ? 0 : random(-10, 11));
  if (rpm < 0) rpm = 0;
  if (mode == SHUTDOWN) vibration = 0.1;

  JsonDocument doc;
  doc["deviceId"] = DEVICE_ID;
  doc["temperature"] = round(temperature * 10) / 10.0;
  doc["vibration"] = round(vibration * 100) / 100.0;
  doc["rpm"] = round(rpm);
  String ts = isoTimestamp();
  if (ts.length() > 0) doc["timestamp"] = ts;

  char payload[200];
  serializeJson(doc, payload);
  mqtt.publish(telemetryTopic.c_str(), payload);
  Serial.printf("[%-8s] %s\n", modeName(mode), payload);

  lcd.setCursor(0, 0);
  lcd.printf("T:%5.1fC V:%4.1f ", temperature, vibration);
  lcd.setCursor(0, 1);
  lcd.printf("%-8s %4.0frpm", modeName(mode), rpm);
}

void setup() {
  Serial.begin(115200);
  pinMode(PIN_LED_RUNNING, OUTPUT);
  pinMode(PIN_LED_REDUCED, OUTPUT);
  pinMode(PIN_LED_SHUTDOWN, OUTPUT);
  showMode();

  lcd.init();
  lcd.backlight();
  lcd.print("AetherOps press");
  lcd.setCursor(0, 1);
  lcd.print(DEVICE_ID);

  telemetryTopic = String("factory/") + DEVICE_ID + "/telemetry";
  commandTopic = String("factory/") + DEVICE_ID + "/commands";

  connectWifi();
  mqtt.setServer(MQTT_HOST, MQTT_PORT);
  mqtt.setBufferSize(512);
  mqtt.setKeepAlive(90);
  mqtt.setCallback(onCommand);
  connectMqtt();
}

void loop() {
  if (WiFi.status() != WL_CONNECTED) connectWifi();
  if (!mqtt.connected()) connectMqtt();
  mqtt.loop();

  if (millis() - lastPublish >= PUBLISH_INTERVAL_MS) {
    lastPublish = millis();
    publishTelemetry();
  }
}
