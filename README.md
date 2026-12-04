# CLOUD AUTO

Android automotive launcher starter project.

## Compatibility
- Minimum Android: 9 (API 28)
- Universal APK (Gradle builds device-compatible DEX; native ABI filters are not required yet)
- Landscape-first responsive dashboard
- GPS speed display after runtime location permission

## Build with GitHub Actions
1. Create a GitHub repository named `CLOUD-AUTO`.
2. Upload the contents of this folder to the repository root (not the enclosing folder).
3. Push to `main`, or open Actions and run **Build CLOUD AUTO APK**.
4. Download the `CLOUD-AUTO-debug` artifact from the completed workflow.

## Current starter features
- Dark/gold dashboard shell
- GPS speed reading in km/h
- Clock and date
- Dashboard cards for map, media, weather, prayer and adhkar
- Bottom shortcut bar
- GitHub Actions APK workflow

## Important
This is the first installable foundation, not the finished launcher. Embedded Google Maps needs a Maps SDK key and billing-enabled Google Cloud project. YouTube playback must use supported YouTube integrations and must not bypass ads or platform restrictions. Weather and prayer times need a location/source configuration. Bluetooth, notification access, deep customization, editable cards, themes and OTA update flow are planned for later stages.
