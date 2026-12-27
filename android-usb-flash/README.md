# USB Flash Mobile

Native Android project for testing whether an Android phone can expose media storage to a television over a USB cable.

## Current status

Version 0.1.0 is a diagnostic foundation. It displays device information and listens for the Android USB state broadcast when the firmware exposes it.

## Important platform limitation

A normal Android application cannot switch a phone into USB Mass Storage gadget mode by itself. That capability is controlled by Android's USB gadget implementation, device kernel and manufacturer firmware. MTP support does not mean a TV will treat the phone as a USB flash drive.

The application must report unknown capabilities as unknown rather than claiming compatibility.

## Build

Requirements:
- JDK 17
- Android SDK Platform 35
- Android Gradle Plugin 8.7.3
- Gradle 8.9 or compatible wrapper

From this directory:

```bash
gradle assembleDebug
```

APK output:

```
app/build/outputs/apk/debug/app-debug.apk
```

## Planned work

1. Improve USB peripheral diagnostics across Android vendors.
2. Add Storage Access Framework media browsing.
3. Evaluate device-specific USB gadget support without requiring root.
4. Add TV interoperability tests and clear compatibility results.
5. Add a GitHub Actions APK build.
