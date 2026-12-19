<p align="center">
  <img src="Screenshots/ScanDev-Logo.png" alt="ScanDev Logo" width="128" />
</p>

# ScanDev

Native Android QR & barcode scanner built with Kotlin, Jetpack Compose, Material 3, CameraX, and bundled ML Kit.

## Download

<p align="center">
  <a href="https://scandev.en.uptodown.com/android" title="Download ScanDev">
    <img src="https://stc.utdstc.com/img/mediakit/download-gio-big-w.png" alt="Download ScanDev on Uptodown" width="200" />
  </a>
</p>

<p align="center">
  <a href="https://github.com/DevSon1024/ScanDev/releases/latest">
    <img src="https://img.shields.io/github/v/release/DevSon1024/ScanDev?label=Download%20Latest%20APK&logo=github&style=for-the-badge" alt="Download Latest APK on GitHub" />
  </a>
</p>

## Demo

<p align="center">
  <img src="Screenshots/ScanDev-Demo.gif" alt="ScanDev Device Demo" width="300" />
</p>

## Screenshots

<p align="center">
  <img src="Screenshots/1-SingleCode_ScannerResult.jpg" alt="Single Scan Result" width="180" />
  <img src="Screenshots/2-MultiCode-ScannerScreen.jpg" alt="Multi Barcode & IMEI Capture" width="180" />
  <img src="Screenshots/3-HistoryScreen.jpg" alt="Offline Scan History" width="180" />
  <img src="Screenshots/4-SettingsScreen.jpg" alt="Settings" width="180" />
</p>

## Features

- **Scan Modes:**
  - **Single:** Instant scan with structured Material 3 result sheet and optional auto-open for URLs.
  - **Multi:** Simultaneous multi-barcode detection with live bounding boxes, tap-to-select, and batch capture (`IMEI 1` / `IMEI 2` Luhn validation, serials, retail codes).
  - **Batch:** Continuous scanning queue with Copy All, Share All, and Clear.
- **Supported Payloads:** UPI (`upi://pay`), Wi-Fi (`WIFI:`), Web URLs, vCard / MECARD contacts, Phone, SMS, Email, Geo coordinates, 15-digit Luhn IMEI, 1D retail barcodes, and plain text.
- **Camera & Vision:** `CameraXViewfinder` (`1920x1080` `ImageAnalysis`), `ZoomSuggestionOptions` auto-zoom, pinch-to-zoom, tap-to-focus, torch toggle, Android Photo Picker gallery import, and direct **Share-to-ScanDev** support for scanning images shared from any app (single & multi-code with clean fallback).
- **Offline-First Storage:** Room scan history (search, category filters, favorites) and Preferences DataStore settings with zero network dependency.

## Tech Stack

- **UI:** Jetpack Compose, Material Design 3, Navigation Compose
- **Camera & Vision:** CameraX `1.7.0` (`camera-compose`, `SessionConfig`), ML Kit Barcode Scanning `17.3.0`
- **Persistence:** Room `2.7.1` (KSP), Preferences DataStore `1.1.4`
- **Build:** AGP `9.5.3`, Kotlin `2.2.10`, Min SDK `24`, Target SDK `37`

## Build Variants & Signing

| Variant | Application ID | App Name |
| --- | --- | --- |
| `debug` | `com.devson.scandev.debug` | ScanDev Beta |
| `release` | `com.devson.scandev` | ScanDev |

Both variants can be installed side-by-side on the same device.

### Release Build

1. Provide `keystore.properties` at the project root (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`).
2. Build R8-minified per-ABI + universal APKs or Play Store AAB:

```powershell
.\gradlew.bat assembleRelease
.\gradlew.bat bundleRelease
```

Output APKs (`armeabi-v7a`, `arm64-v8a`, `x86`, `x86_64`, `universal`) are written to `app/build/outputs/apk/release/`.
