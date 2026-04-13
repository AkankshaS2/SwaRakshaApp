# 🛡️ SwaRaksha – Real-Time Women's Safety App

A **privacy-first Android application** that detects distress sounds in real-time using on-device AI, and automatically sends emergency SMS alerts with GPS location to trusted contacts.

---

## 🚀 Quick Start

### Prerequisites
- Android Studio Hedgehog (2023.1.1) or newer
- Android SDK 34
- JDK 17
- A physical Android device (API 26+) — microphone and SMS require real hardware

### Setup Steps

1. **Clone / open the project in Android Studio**
2. **Add the TFLite model** (required before building):
   - Place your trained `swaraksha_model.tflite` file into:
     ```
     app/src/main/assets/swaraksha_model.tflite
     ```
   - See [Model Training](#-model-training) section below for how to create it.

3. **Sync Gradle** — Android Studio will prompt automatically

4. **Run on device** — connect a physical Android device and click ▶️

---

## 📁 Project Structure

```
SwaRaksha/
├── app/src/main/
│   ├── java/com/swaraksha/
│   │   ├── audio/
│   │   │   ├── AudioCaptureModule.kt     # Microphone capture (16kHz PCM)
│   │   │   └── MFCCProcessor.kt          # MFCC feature extraction
│   │   ├── ml/
│   │   │   ├── TFLiteInferenceEngine.kt  # TFLite model runner
│   │   │   └── DecisionEngine.kt         # False-positive reduction logic
│   │   ├── location/
│   │   │   └── LocationModule.kt         # GPS location via FusedLocationProvider
│   │   ├── alert/
│   │   │   ├── AlertSystem.kt            # SMS alert dispatcher
│   │   │   └── ContactManager.kt         # Emergency contacts storage
│   │   ├── service/
│   │   │   ├── SafetyMonitoringService.kt # Core foreground service
│   │   │   └── BootReceiver.kt           # Auto-start on boot
│   │   └── ui/
│   │       ├── MainActivity.kt           # Home screen
│   │       ├── ContactsActivity.kt       # Contact management
│   │       └── ContactsAdapter.kt        # RecyclerView adapter
│   ├── assets/
│   │   └── swaraksha_model.tflite        # ← Place your model here
│   ├── res/
│   │   ├── layout/                       # XML layouts
│   │   ├── values/                       # Colors, strings, themes
│   │   └── drawable/                     # Icons
│   └── AndroidManifest.xml
└── app/src/test/                         # Unit tests
```

---

## 🧠 Model Training

The app expects a TensorFlow Lite model at `app/src/main/assets/swaraksha_model.tflite`.

### Input Shape
```
[1, 40, 100]  → (batch, num_mfcc, num_frames)
```

### Output Shape
```
[1, 2]  → [safe_probability, danger_probability]
```

### Training (Python)

```python
import tensorflow as tf
from tensorflow import keras

# Example model architecture
model = keras.Sequential([
    keras.layers.Input(shape=(40, 100)),
    keras.layers.Conv1D(32, 3, activation='relu'),
    keras.layers.GlobalAveragePooling1D(),
    keras.layers.Dense(64, activation='relu'),
    keras.layers.Dense(2, activation='softmax')  # [safe, danger]
])

model.compile(optimizer='adam', loss='categorical_crossentropy', metrics=['accuracy'])
model.fit(X_train, y_train, epochs=20)

# Convert to TFLite
converter = tf.lite.TFLiteConverter.from_keras_model(model)
converter.optimizations = [tf.lite.Optimize.DEFAULT]  # INT8 quantization
tflite_model = converter.convert()

with open('swaraksha_model.tflite', 'wb') as f:
    f.write(tflite_model)
```

> **Dataset recommendation**: Use [ESC-50](https://github.com/karolpiczak/ESC-50) or [AudioSet](https://research.google.com/audioset/) augmented with scream/distress samples.

---

## ⚙️ Configuration

Key parameters in `DecisionEngine.kt`:

| Parameter | Default | Description |
|-----------|---------|-------------|
| `confidenceThreshold` | `0.80` | Minimum danger probability to consider |
| `requiredConsecutive` | `3` | Detections required before alert fires |
| `cooldownMillis` | `60000` | Minimum ms between alerts (1 minute) |

---

## 🔒 Permissions Required

| Permission | Purpose |
|------------|---------|
| `RECORD_AUDIO` | Microphone access for danger detection |
| `SEND_SMS` | Dispatch emergency SMS alerts |
| `ACCESS_FINE_LOCATION` | GPS location for alert messages |
| `FOREGROUND_SERVICE` | Keep monitoring alive in background |
| `POST_NOTIFICATIONS` | Show persistent monitoring notification |

---

## 🧪 Running Tests

```bash
./gradlew test
```

Tests cover:
- `DecisionEngineTest` — threshold, consecutive logic, cooldown
- `MFCCProcessorTest` — output shape, NaN/Inf checks
- `ContactManagerTest` — add/remove/parse contacts

---

## 🚀 Future Scope

- [ ] Shake detection trigger
- [ ] Voice keyword activation ("Help!")
- [ ] Emergency contact management UI improvements
- [ ] Wearable device integration
- [ ] Multi-language support

---

## 📄 License

This project is intended for educational, hackathon, and public safety use.

---

**Built with ❤️ for women's safety | SwaRaksha**
