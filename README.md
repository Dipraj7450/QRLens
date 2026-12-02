# QRLens — QR & Barcode Scanner Utility

**QRLens** is a native Kotlin & Jetpack Compose Android application designed around a minimalist Black × White × Electric Yellow aesthetic (`#191919` / `#252525` / `#FFC928` / `#FFFFFF`) with a custom Canvas hollow-morphing floating navigation dock. It operates completely locally on-device with zero ads, zero tracking, and minimal permissions.

## Key Capabilities

- **First-Launch Welcome & Gesture-Driven Navigation**: Curved monochrome + electric-yellow onboarding on first launch, followed by a `HorizontalPager` shell (`Create` ↔ `Scan` ↔ `History`) synchronized with a custom spring-animated concave dock (`HollowMorphNavBar`) and reduced-motion accessibility support.
- **Live CameraX + ML Kit Scanning**: Instant 1D & 2D barcode detection with animated electric-yellow reticle, double-tap 2x zoom toggle, multi-touch pinch-to-zoom, vertical swipe zoom drawer, flashlight toggle, front/rear camera switching, haptic feedback, and scan tone.
- **Zero-Permission Photo Scanning**: Uses Android Photo Picker (`PickVisualMedia`) to scan QR codes and barcodes from gallery images and screenshots, including multi-barcode horizontal swipe selection.
- **Supported Formats**: QR Code, Data Matrix, Aztec, PDF417, EAN-8, EAN-13, UPC-A, UPC-E, Code 39, Code 93, Code 128, Codabar, ITF, GS1 DataBar (via image fallback), plus ISBN-10, ISBN-13, JAN, and GTIN classification.
- **Intelligent Result Views & Safe Actions**: Rounded yellow-bordered QR preview, Save/Copy/Share circular actions, expandable detail/inventory sheet, and contextual actions for URLs (with suspicious-link analysis and Chrome Custom Tabs), Wi-Fi, vCard/MeCard contacts, Calendar events, Phone, Email, SMS, Geographic coordinates, Product barcodes, and Plain text.
- **QR Code Generator & Export**: Create QR codes for 10 payload types (plus a local "My Contact Card"), customize monochrome/yellow presets and error correction (`L/M/Q/H`), save 1024×1024 PNGs via Storage Access Framework, and share via `FileProvider`.
- **Persistent Room History & Inventory Management**: Search, filter by format/content type/favorites/inventory, swipe-to-delete, multi-select batch actions, and attach notes, SKUs, quantities, categories, and product descriptions.
- **RFC-4180 UTF-8 CSV Export**: Export all, filtered, or selected records with Excel-compatible UTF-8 BOM and inventory columns.
- **Custom Product Search Engines**: Pre-seeded providers (Google, Open Food Facts, DuckDuckGo, Amazon, BookFinder) plus full custom URL template management (`{barcode}`).

## Architecture & Packages

- `welcome`, `navigation`, `ui.motion`, `ui.components`: First-launch welcome, type-safe routes, spring motion specs, and custom `HollowMorphNavBar`.
- `barcode`: Format enums, semantic subtype classifiers, and payload parsers.
- `camera` & `scanner`: CameraX lifecycle preview, zoom/torch/gesture controls, ML Kit analyzer, ZXing image fallback, and haptic/tone feedback.
- `result`: Intelligent result screens, type-specific action panels, multi-code pager, and Android intent dispatchers.
- `security`: Local URL phishing/risk analyzer (never auto-opens links or assumes HTTPS alone implies safety).
- `generator`: Payload builders, ZXing QR bitmap encoder, and PNG SAF/FileProvider exporter.
- `history` & `annotations`: Room database, DAOs, repositories, search/filter ViewModel, and inventory editor.
- `export`: UTF-8 CSV serializer and SAF/share flows.
- `search`, `settings`, `billing`: Custom search engines, DataStore preferences (including Charcoal Dark / Minimal Light and Reduced Motion), Help/About screens, and unlocked capability manifest.

## Compatibility Notes

- **Minimum Android Version**: `minSdk = 24` (Android 7.0) to match Jetpack Compose Material 3, CameraX 1.5.0, and ML Kit Barcode Scanning requirements (`compileSdk = 36`, `targetSdk = 36`).
- **Wi-Fi Connection Behavior**:
  - Android 11+ (API 30+): Opens system `ACTION_WIFI_ADD_NETWORKS` confirmation dialog.
  - Android 10 (API 29): Submits a `WifiNetworkSuggestion` via `WifiManager`.
  - Android 7.0–9 (API 24–28): Copies the password to clipboard and opens Android Wi-Fi Settings.

## Build & Test Instructions

```bash
# Run unit & Robolectric tests
gradle :app:testDebugUnitTest

# Build Debug APK
gradle :app:assembleDebug

# Build Release APK / App Bundle (configure keystore env vars KEYSTORE_PATH, STORE_PASSWORD, KEY_PASSWORD)
gradle :app:assembleRelease
gradle :app:bundleRelease
```
