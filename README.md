# MetaSU — ROOTBEAR-Lantern Root Demo

A pure-Java Android root demo app for Meta Horizon OS headsets (Quest 2, Quest 3, Quest Pro).

## Features

- **Root → Rooted** button with visual toggle
- **Auto-detects** device model, chipset (XR1 vs XR2), kernel version, and root chain support
- **Features** button showing T1–T5 verified defects:

  | Target | Defect |
  |--------|--------|
  | T1 | TaskContainerMgr: zero caller auth on createVirtualDevice |
  | T2 | PermissionManagerService: forged AttributionSourceState attack |
  | T3 | IdleShutdownService: exported receiver → PowerManager.shutdown() |
  | T4 | FidoAuthenticatorServiceImpl: makeCredential stub, importPasskey path |
  | T5 | ShaderCacheManagerService: symlink escape in resolvePackageDir() |

- **TIRAMISU Dirty Pipe** exploit (CVE-2022-0847) support note
- **ROOTBEAR-Lantern** kernel exploit support (CVE-2026-145930, CVE-2026-53365)

## Build

```
.\gradlew.bat app:assembleDebug
```

Install to headset:

```
adb push app\build\outputs\apk\debug\app-debug.apk /data/local/tmp/
adb shell cmd package install /data/local/tmp/app-debug.apk
```

## Devices

| Device | Chipset | Supported Exploits |
|--------|---------|-------------------|
| Quest 2 | Snapdragon XR1 (SD 835) | Dirty Pipe (Tiramisu), vsockdrop (if kernel ≥6.7) |
| Quest 3 | Snapdragon XR2 Gen 2 | Dirty Wrap + vsockdrop (fully supported) |
| Quest Pro | Snapdragon XR1 (SD 865) | Dirty Pipe |

Auto-detection works via `/proc/cpuinfo`, `/proc/version`, and `Build.*` properties.

## Source

- `MainActivity.java` — main app (480 KB Dopamine UI, Lars Fröder style)
- `DeviceInfo.java` — device detection (model, chipset, kernel, support)
- `DemoAction.java` — root demo action
- `ConsoleLog.java` — session log
- `FontChoice.java` — font management

## Root Chain

```
Untrusted app
    ↓
Userspace entry (T1–T5 verified)
    ↓
system_server (UID 1000)
    ↓
Kernel exploit (Dirty Wrap / Dirty Pipe)
    ↓
su → root
```

## Notes

- All T1–T5 defects confirmed against retail SELinux policy (Horizon OS build 53145330037100520)
- MetaSU runs as a pure-Java app with no native dependencies
- Demo mode can run with or without modules enabled
