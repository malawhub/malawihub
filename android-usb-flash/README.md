# USB Flash Mobile

USB Flash Mobile is an Android project with one clear target: make a compatible Android phone appear to a television or other USB host as a normal USB flash drive, so the host can browse files.

## Current status

Version 0.1.1 is a diagnostic foundation. It identifies the phone, reads the sticky Android USB state when available, distinguishes unknown values from explicit false values, and lists devices connected to the phone in USB host mode.

This is not yet a USB Mass Storage implementation. A successful APK build proves that the app compiles; it does not prove that a TV can browse the phone.

## Engineering reality

Android has separate USB roles and transfer protocols:

- **USB host mode:** the phone controls a connected peripheral.
- **USB peripheral/gadget mode:** the phone presents itself to a host such as a TV.
- **MTP/PTP:** media/file transfer protocols. A TV must explicitly support them.
- **USB Mass Storage (MSC):** the mode most televisions expect from a conventional flash drive.

A normal third-party Android application cannot universally switch arbitrary phones into MSC mode. Gadget functions are controlled by the device's Android build, kernel and vendor implementation, and changing them commonly requires privileged system access. USB OTG support alone does not prove that the phone can expose itself as MSC.

The project will pursue the strongest safe path available on each device, report capability honestly, and never label MTP as MSC.

## Development strategy

1. Build a vendor-aware, read-only USB capability report.
2. Add a user-controlled media picker and file inventory using Android's Storage Access Framework. (Initial top-level folder inspection is now implemented.)
3. Investigate documented, non-root ways to request supported USB modes through Android/vendor interfaces.
4. For devices that cannot expose MSC through a normal app, evaluate an optional device-specific system integration path. It must be opt-in, documented and tested; no blind writes to USB gadget sysfs/configfs.
5. Test actual TV interoperability and maintain a device/TV compatibility matrix.
6. Keep the normal app useful even on devices that cannot provide MSC.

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

## Release status

Debug builds are produced by the GitHub Actions workflow. Debug APKs are for controlled testing, not production distribution.
