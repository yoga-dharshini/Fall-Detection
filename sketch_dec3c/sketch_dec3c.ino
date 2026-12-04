
#include <WiFi.h>
#include <HTTPClient.h>
#include <Wire.h>
#include <Adafruit_GFX.h>
#include <Adafruit_SSD1306.h>
#include <math.h>

// ---------------- WIFI SETTINGS ----------------

const char* WIFI_SSID = "Yoga's VivoY400";
const char* WIFI_PASS = "s3qntzirfg2";
const char* SERVER    = "http://10.63.31.7:8080";

// ---------------- PIN SETTINGS ----------------

const int MPU_ADDR = 0x68;
const int BUZZER_PIN = 25;
const int LED_PIN = 26;
const int BUTTON_PIN = 27;

// ---------------- FALL DETECTION SETTINGS ----------------

const float IMPACT_G = 2.5;
const float FREEFALL_G = 0.7;
const float POSTURE_CHANGE_DEG = 45.0;

const unsigned long FREEFALL_WINDOW = 700;
const unsigned long POSTURE_WAIT = 1500;
const unsigned long IGNORE_TIME = 3000;

// ---------------- OLED ----------------

Adafruit_SSD1306 display(128, 64, &Wire, -1);

// ---------------- SHARED VARIABLES ----------------

volatile bool alarmActive = false;
volatile bool sendFallFlag = false;
volatile bool sendCancelFlag = false;

volatile float fallG = 0;
volatile float lastTotal = 1.0;

// ---------------- TIMERS ----------------

unsigned long freefallTime = 0;
unsigned long ignoreUntil = 0;
unsigned long lastDisplay = 0;
unsigned long candidateTime = 0;

// ---------------- FALL DETECTION STATE ----------------

bool freefallDetected = false;
bool fallCandidate = false;
bool baselineReady = false;

float baselineX = 0;
float baselineY = 0;
float baselineZ = 0;

float postX = 0;
float postY = 0;
float postZ = 0;

int postSamples = 0;

float candidateImpactG = 0;

// ---------------- ACCELERATION STRUCTURE ----------------

struct AccelData {
  float x;
  float y;
  float z;
  float total;
};

// ---------------- READ MPU6050 ----------------

AccelData readAcceleration() {

  Wire.beginTransmission(MPU_ADDR);
  Wire.write(0x3B);
  Wire.endTransmission(false);

  Wire.requestFrom(MPU_ADDR, 6, true);

  if (Wire.available() < 6) {
    return {0, 0, 1, 1};
  }

  int16_t rx = (Wire.read() << 8) | Wire.read();
  int16_t ry = (Wire.read() << 8) | Wire.read();
  int16_t rz = (Wire.read() << 8) | Wire.read();

  AccelData a;

  // MPU6050 default +/-2g sensitivity
  a.x = rx / 16384.0;
  a.y = ry / 16384.0;
  a.z = rz / 16384.0;

  a.total = sqrt(
    a.x * a.x +
    a.y * a.y +
    a.z * a.z
  );

  return a;
}

// ---------------- CALCULATE POSTURE ANGLE ----------------

float calculateAngle(
  float x1, float y1, float z1,
  float x2, float y2, float z2
) {

  float dot = x1*x2 + y1*y2 + z1*z2;

  float mag1 = sqrt(x1*x1 + y1*y1 + z1*z1);
  float mag2 = sqrt(x2*x2 + y2*y2 + z2*z2);

  if (mag1 < 0.01 || mag2 < 0.01) {
    return 0;
  }

  float cosine = dot / (mag1 * mag2);

  cosine = constrain(cosine, -1.0, 1.0);

  return acos(cosine) * 180.0 / PI;
}

// ---------------- RESET FALL CHECK ----------------

void resetFallCandidate() {

  fallCandidate = false;

  postX = 0;
  postY = 0;
  postZ = 0;

  postSamples = 0;

  freefallDetected = false;
}

// ---------------- CONFIRM FALL ----------------

void confirmFall(float impactG) {

  alarmActive = true;

  digitalWrite(BUZZER_PIN, HIGH);
  digitalWrite(LED_PIN, HIGH);

  fallG = impactG;

  sendFallFlag = true;

  showStatus();

  Serial.print("CONFIRMED FALL: ");
  Serial.print(impactG);
  Serial.println(" g");
}

// ---------------- SEND HTTP REQUEST ----------------

void sendToServer(String path) {

  if (WiFi.status() != WL_CONNECTED) {
    return;
  }

  HTTPClient http;

  http.setConnectTimeout(1000);
  http.setTimeout(1000);

  http.begin(String(SERVER) + path);

  int response = http.GET();

  Serial.print("HTTP response: ");
  Serial.println(response);

  http.end();
}

// ---------------- NETWORK BACKGROUND TASK ----------------

void networkTask(void* param) {

  unsigned long lastBeat = 0;

  for (;;) {

    if (sendFallFlag) {

      sendFallFlag = false;

      sendToServer(
        "/fall?g=" + String((float)fallG, 2)
      );
    }

    if (sendCancelFlag) {

      sendCancelFlag = false;

      sendToServer("/cancel");
    }

    if (millis() - lastBeat > 1000) {

      lastBeat = millis();

      sendToServer(
        "/status?g=" +
        String((float)lastTotal, 2) +
        "&alarm=" +
        String(alarmActive ? 1 : 0)
      );
    }

    vTaskDelay(20 / portTICK_PERIOD_MS);
  }
}

// ---------------- OLED STATUS ----------------

void showStatus() {

  display.clearDisplay();

  display.setTextWrap(false);
  display.setTextColor(SSD1306_WHITE);

  if (alarmActive) {

    display.setTextSize(2);

    display.setCursor(0, 0);
    display.print("FALL");

    display.setCursor(0, 18);
    display.print("DETECTED");

    display.setTextSize(1);

    display.setCursor(0, 44);
    display.print("Press button");

    display.setCursor(0, 54);
    display.print("to stop alarm");

  } else {

    display.setTextSize(2);

    display.setCursor(0, 0);
    display.print("Fall");

    display.setCursor(0, 16);
    display.print("Detector");

    display.setTextSize(1);

    display.setCursor(0, 36);
    display.print("Status: OK");

    display.setCursor(0, 46);
    display.print("Accel: ");

    display.print((float)lastTotal, 2);
    display.print(" g");

    display.setCursor(0, 56);
    display.print("WiFi: ");

    display.print(
      WiFi.status() == WL_CONNECTED
      ? "Connected"
      : "Offline"
    );
  }

  display.display();
}

// ---------------- OLED MESSAGE ----------------

void showMessage(
  const char* l1,
  const char* l2 = ""
) {

  display.clearDisplay();

  display.setTextWrap(false);
  display.setTextSize(1);
  display.setTextColor(SSD1306_WHITE);

  display.setCursor(0, 0);

  display.println(l1);
  display.println(l2);

  display.display();
}

// ---------------- SETUP ----------------

void setup() {

  Serial.begin(115200);

  Wire.begin(21, 22);

  pinMode(BUZZER_PIN, OUTPUT);
  pinMode(LED_PIN, OUTPUT);
  pinMode(BUTTON_PIN, INPUT_PULLUP);

  digitalWrite(BUZZER_PIN, LOW);
  digitalWrite(LED_PIN, LOW);

  // Initialize OLED

  if (!display.begin(
    SSD1306_SWITCHCAPVCC,
    0x3C
  )) {

    Serial.println("OLED not found at 0x3C");

  }

  showMessage("Fall Detector", "Starting...");

  // Wake MPU6050

  Wire.beginTransmission(MPU_ADDR);
  Wire.write(0x6B);
  Wire.write(0);
  Wire.endTransmission(true);

  // Configure WiFi

  WiFi.mode(WIFI_STA);
  WiFi.setAutoReconnect(true);

  WiFi.begin(WIFI_SSID, WIFI_PASS);

  showMessage("Connecting to WiFi...");

  unsigned long start = millis();

  while (
    WiFi.status() != WL_CONNECTED &&
    millis() - start < 20000
  ) {

    delay(500);
    Serial.print(".");
  }

  if (WiFi.status() == WL_CONNECTED) {

    Serial.println("\nWiFi connected");

    Serial.print("ESP32 IP: ");
    Serial.println(WiFi.localIP());

    showMessage(
      "WiFi connected",
      WiFi.localIP().toString().c_str()
    );

  } else {

    Serial.println("\nWiFi failed");

    showMessage(
      "WiFi failed",
      "Running offline"
    );
  }

  delay(1500);

  // Start network task

  xTaskCreatePinnedToCore(
    networkTask,
    "net",
    8192,
    NULL,
    1,
    NULL,
    0
  );

  Serial.println("Fall detector ready");
}

// ---------------- MAIN LOOP ----------------

void loop() {

  AccelData a = readAcceleration();

  float total = a.total;

  lastTotal = total;

  // Stage 0: Establish normal body orientation

  if (
    !alarmActive &&
    !fallCandidate &&
    total > 0.85 &&
    total < 1.15
  ) {

    if (!baselineReady) {

      baselineX = a.x;
      baselineY = a.y;
      baselineZ = a.z;

      baselineReady = true;

    } else {

      const float alpha = 0.05;

      baselineX =
        alpha * a.x +
        (1 - alpha) * baselineX;

      baselineY =
        alpha * a.y +
        (1 - alpha) * baselineY;

      baselineZ =
        alpha * a.z +
        (1 - alpha) * baselineZ;
    }
  }

  // Stage 1: Detect possible free fall

  if (
    !alarmActive &&
    !fallCandidate &&
    total < FREEFALL_G
  ) {

    freefallDetected = true;
    freefallTime = millis();
  }

  // Expire old free-fall event

  if (
    freefallDetected &&
    millis() - freefallTime > FREEFALL_WINDOW
  ) {

    freefallDetected = false;
  }

  // Stage 2: Detect impact

  if (
    !alarmActive &&
    !fallCandidate &&
    millis() > ignoreUntil &&
    baselineReady
  ) {

    bool strongImpact = total > IMPACT_G;

    bool impactAfterFreefall =
      freefallDetected &&
      millis() - freefallTime < FREEFALL_WINDOW &&
      total > 1.8;

    if (strongImpact || impactAfterFreefall) {

      fallCandidate = true;

      candidateTime = millis();

      candidateImpactG = total;

      postX = 0;
      postY = 0;
      postZ = 0;

      postSamples = 0;

      Serial.println(
        "Possible fall - checking posture..."
      );
    }
  }

  // Stage 3: Check body posture after impact

  if (fallCandidate && !alarmActive) {

    if (
      total > 0.75 &&
      total < 1.25
    ) {

      postX += a.x;
      postY += a.y;
      postZ += a.z;

      postSamples++;
    }

    if (
      millis() - candidateTime >= POSTURE_WAIT
    ) {

      if (postSamples >= 20) {

        float avgX = postX / postSamples;
        float avgY = postY / postSamples;
        float avgZ = postZ / postSamples;

        float angle = calculateAngle(
          baselineX,
          baselineY,
          baselineZ,
          avgX,
          avgY,
          avgZ
        );

        Serial.print("Posture change: ");
        Serial.print(angle);
        Serial.println(" degrees");

        if (angle >= POSTURE_CHANGE_DEG) {

          confirmFall(candidateImpactG);

        } else {

          Serial.println(
            "Fall not confirmed - normal movement possible"
          );

          resetFallCandidate();
        }

      } else {

        Serial.println(
          "Not enough stable readings - fall not confirmed"
        );

        resetFallCandidate();
      }
    }
  }

  // Stage 4: Button cancels alarm

  if (
    alarmActive &&
    digitalRead(BUTTON_PIN) == LOW
  ) {

    delay(30);

    if (digitalRead(BUTTON_PIN) == LOW) {

      alarmActive = false;

      digitalWrite(BUZZER_PIN, LOW);
      digitalWrite(LED_PIN, LOW);

      resetFallCandidate();

      ignoreUntil = millis() + IGNORE_TIME;

      sendCancelFlag = true;

      showStatus();

      Serial.println("Alarm stopped");
    }
  }

  // Refresh OLED

  if (
    !alarmActive &&
    millis() - lastDisplay > 250
  ) {

    lastDisplay = millis();

    showStatus();
  }

  delay(10);
}
