# MechaTools — Mechatronics Engineering Toolkit (Android)

Kotlin + Jetpack Compose (Material 3) Android app with an industrial Dark Mode UI.

## Included Tools
1. **Live Hardware Sensors & Camera**
   - **Vibration & FFT RPM Analyzer**: High-rate Accelerometer + live waveform + 256-pt Radix-2 FFT (Dominant Hz, RPM, Peak G).
   - **Camera Stroboscope & PCB Magnifier**: Flash RPM Stroboscope Tachometer (1–35 Hz / 60–2100 RPM) + Zoomed PCB/SMD Inspection Camera with Torch & Crosshair.
   - **Digital Inclinometer / Spirit Level**: Pitch & Roll with relative Zero calibration.
   - **Light Meter (Lux)**: Live illuminance + Min / Max / Avg trend.
   - **Sound / Decibel Meter (dB SPL)**: Live machine acoustic monitor (`AudioRecord`).
   - **Magnetometer / EMF Detector**: 3-axis µT flux + anomaly threshold.
   - **All-in-One Extra Sensor Suite**: IR Proximity Parts Counter, Gyroscope (°/s), Barometer/Altimeter, and USB/Battery Power Diagnostics (V, mA, W, °C).

2. **Hardware Connectivity (ESP32 / Arduino)**
   - **BLE Controller & Telemetry (NimBLE Multi-Client)**: Scan & Connect, 4 Relays (`R1`–`R4`), PWM Slider (`0–255`), Emergency Stop (`ESTOP`), live Telemetry Console.
   - **Wi-Fi / HTTP / MQTT 3.1.1 Controller**: Quick REST GET/POST & pure-Kotlin MQTT publisher.
   - **USB-OTG Serial Monitor & Plotter**: Direct OTG cable link (ESP32, CP210x, CH340, FTDI, Arduino, STM32) with terminal & live numeric plotter.

3. **Engineering Calculators & Reference**
   - Resistor Color Code (4-band & 5-band) + SMD Code Decoder
   - Ohm's Law, Power & LED Series Resistor (3.3V / 5V / 12V / 24V PLC)
   - Voltage Divider, RC Filter & PWM Duty/Bit Converter
   - Stepper Motor Steps/mm (Belt & Leadscrew) & Gear Ratio Calculator
   - Pinout Cheat Sheet (ESP32 + Strapping Pins, Arduino Uno/Nano, STM32, I2C/SPI/UART/RS485)
   - Tap-to-RPM / Cycle Time Calculator

## Building the APK
Open `/MechaTools` in **Android Studio** and click **Build > Build APK(s)**, or run:
```bash
gradle assembleDebug
```
Output APK: `app/build/outputs/apk/debug/app-debug.apk`.
