# USB Mass Storage device research

Last reviewed: 2026-12-30

## Objective

USB Flash Mobile must present the phone as a genuine USB Mass Storage Class (MSC) peripheral so a TV can enumerate a disk. MTP/PTP, USB host/OTG mode, and exporting a FAT16 image are not equivalent to this function.

## Device evidence

### HONOR X6b — JDY-LX2

User-provided read-only diagnostics:

- Android 14; build `JDY-L52 8.0.0.508(C186E8)`
- Kernel reported by the device: `4.19.191-gcf5d6888cb1e-dirty`
- USB controller property: `musb-hdrc`
- `sys.usb.configfs=1`
- `sys.usb.config` and `sys.usb.state`: `manufacture`
- `/sys/class/udc`, `/sys/kernel/config`, `/config`, and `/sys/class/android_usb` listings were denied by permissions.
- `/proc/modules` yielded no matching USB gadget or mass-storage module lines.
- `dmesg` yielded no accessible matching lines.

Interpretation: the gadget controller, ConfigFS contents, and MSC kernel option are not verified. A ConfigFS property value is not proof that the mass-storage function is compiled in or exposed. No conclusion of support or absence is justified.

### Samsung Galaxy A05 — SM-A055F

User-provided read-only diagnostics:

- Android 15; build `AP3A.240905.015.A2.A055FXXSKDZL1`
- Kernel: `6.6.127-android15-8-abA055FXXSKDZL1-4k`
- USB controller property: `musb-hdrc`
- `sys.usb.configfs=2`
- `sys.usb.config` and `sys.usb.state`: `sec_charging`
- `ro.sys.usb.storage.type=mtp`
- `storage.support.usb=1`
- `init.svc.usbd=stopped`
- `/proc/modules` yielded no matching USB gadget or mass-storage module lines.

Interpretation: Samsung currently reports a charging-only USB function and an MTP storage type. These are not evidence of MSC gadget support. The ConfigFS property value `2` is vendor-specific state and must not be interpreted as a count or feature guarantee. Kernel configuration and gadget directory visibility have not yet been established for this device.

## Kernel requirements

Linux kernel Kconfig distinguishes the generic ConfigFS gadget framework from its Mass Storage function. In the upstream kernel Kconfig, `CONFIG_USB_CONFIGFS_MASS_STORAGE` depends on `USB_CONFIGFS` and `BLOCK`, and selects `USB_F_MASS_STORAGE`. The kernel's gadget ConfigFS documentation also requires a USB Device Controller (UDC) and a configured gadget. Therefore, confirming only ConfigFS or a controller property is insufficient.

References:
- Linux kernel gadget Kconfig: https://android.googlesource.com/kernel/common/+/refs/heads/android-mainline/drivers/usb/gadget/Kconfig
- Linux kernel ConfigFS gadget documentation: https://android.googlesource.com/kernel/common/+/refs/heads/android15-6.6-2026-04/Documentation/usb/gadget_configfs.rst
- Samsung Galaxy A05 kernel repository is referenced in the KernelSU device request for SM-A055F/M (MT6768): https://github.com/rsuntkOrgs/android_kernel_samsung_a05

## Findings from public device research

- A KernelSU device request identifies SM-A055F/M as Samsung Galaxy A05 on MT6768 and links a device-specific kernel source repository. This is a useful source lead, not proof that the user's exact Android 15 build has MSC enabled.
- Public A05 kernel releases exist for other firmware revisions. They are not a safe substitute for the user's exact stock kernel and must not be flashed.
- Public device metadata for HONOR JDY-LX2 is inconsistent with the kernel string supplied directly by the user's device. Use the device's own diagnostic output as the primary record and inspect the exact firmware source before making any kernel claim.

## Next evidence required

1. Obtain the exact Samsung kernel source/config corresponding to build `A055FXXSKDZL1` and inspect:
   - `CONFIG_USB_GADGET`
   - `CONFIG_USB_CONFIGFS`
   - `CONFIG_USB_CONFIGFS_MASS_STORAGE`
   - `CONFIG_USB_F_MASS_STORAGE`
   - relevant MediaTek UDC/controller options.
2. Identify the exact HONOR firmware/kernel source matching `JDY-L52 8.0.0.508(C186E8)`; inspect the same options and the vendor USB gadget implementation.
3. Determine whether each stock firmware exposes a supported, permission-controlled vendor interface for selecting MSC. Do not assume generic ConfigFS paths or properties are writable.
4. Only after source/config evidence, design an optional device-specific privileged integration. Keep it disabled by default and do not modify the live USB gadget until a safe, reversible procedure is proven.
5. Actual MSC enumeration and read/write interoperability remain unverified until a controlled USB-host test is performed. The user has asked to defer TV testing.

## Safety and product claims

- Do not root, unlock the bootloader, flash a kernel, change USB properties, or write to sysfs/ConfigFS as part of read-only investigation.
- Do not claim that either phone supports MSC yet.
- Keep the common FAT16 image/file-management code separate from device-specific USB activation.
- A successful APK build or FAT16 unit test does not prove MSC operation or TV compatibility.


## Follow-up source inspection (2026-12-30)

### Samsung source lead: useful but not an exact match

Inspected public repository `physwizz/A055f`, default branch `main`, commit `cff5fceddffb446a1e61c4884de039876888eca6`.

- Its `Makefile` identifies the source as Linux 4.19.191.
- Its `arch/arm64/configs/a05m_00_defconfig` contains:
  - `CONFIG_USB_CONFIGFS_MASS_STORAGE=y`
  - `CONFIG_USB_CONFIGFS_SERIAL=y`
  - MediaTek MUSB dual-role/QMU options.
- This is positive evidence that an A05-family 4.19.191 kernel configuration enabled ConfigFS mass storage.
- It is **not** the user's installed kernel: the user's SM-A055F reports Linux 6.6.127 and firmware `A055FXXSKDZL1`. Therefore this repository/config cannot certify the user's current kernel. Do not flash its releases or use its kernel binaries.

The exact Samsung firmware string was found in public firmware metadata, which independently agrees with the user's reported build and kernel version. No exact matching 6.6.127 kernel source/config was located in this inspection.

### HONOR source lead: unresolved

The device's own `uname -r` output (`4.19.191-gcf5d6888cb1e-dirty`) remains the primary evidence. Public device metadata found during research reports a different kernel version for JDY-LX2; this conflict means that metadata must not be used to infer the installed kernel configuration. No exact source tree matching the user's firmware build `JDY-L52 8.0.0.508(C186E8)` was located.

### Updated conclusions

- Samsung: an older A05-family kernel source has MSC ConfigFS enabled, but this is not the installed 6.6.127 kernel. Current-device MSC support remains unknown.
- HONOR: no exact matching source/config located; MSC support remains unknown.
- Neither device should be modified based on these source leads.
- Next work should seek Samsung's exact 6.6.127 source/config and HONOR's exact firmware-matched kernel source. If those cannot be obtained, a controlled runtime capability check will still be needed, but it must not write gadget configuration or alter USB mode.

## Follow-up source search (2026-12-30, second pass)

### Samsung Android 15 / 6.6 source candidate

- Samsung's own device update page lists the user's exact build string `A055FXXSKDZL1` as an Android 15 Galaxy A05 update. This confirms the firmware identity, but Samsung's update page does not publish the kernel configuration.
- A public community repository, `Theman-Fromfar/a05m-kernel-6.6`, describes itself as an A05 One UI 7 / Android 15 6.6 kernel source. Its GitHub repository metadata reports its last push as 2025-09-19, and its release page identifies a kernel version of 6.6.50. The user's installed kernel is 6.6.127. This is therefore an older community source candidate, not an exact source match.
- The inspected repository tree did not expose a clearly device-matched defconfig for the user's firmware. Searching that repository for `USB_CONFIGFS_MASS_STORAGE` did not return a device-specific configuration result. Do not infer MSC is enabled or disabled from the presence of generic Linux gadget documentation in the source tree.
- A05 community development notes also warn that the newer 6.6 GKI/vendor setup is firmware-sensitive. This reinforces the decision not to flash or adapt an unrelated kernel binary.

### HONOR source search

- A GitHub repository search for `JDY-LX2 kernel HONOR MT6768` and `JDY-L52 kernel source` did not surface a matching public source repository.
- A third-party firmware listing contains other JDY-L52 builds, but not a verified source/config matching the user's exact `JDY-L52 8.0.0.508(C186E8)` installation. Firmware listings are not kernel source and cannot establish the MSC Kconfig state.

### Second-pass conclusion

No exact matching source/config has been found for either installed phone:
- Samsung SM-A055F: the public Android 15 6.6 source lead is version 6.6.50, while the installed kernel is 6.6.127.
- HONOR JDY-LX2: no exact firmware-matched kernel source was found.

The next safe route is to inspect read-only runtime evidence on each phone, not to flash community kernels. Samsung has not yet had a confirmed readable `/proc/config.gz` result in the recorded diagnostics. If the user is willing, one bounded read-only check on the Samsung may reveal the running kernel's config; if it is absent or permission-denied, stop rather than attempting privileged access. HONOR's previous config read was inaccessible, so repeating the same check there is not useful.


## Second source inspection (2026-12-30)

### Samsung A05 Android 15 / Linux 6.6 source lead

Located public repository [Theman-Fromfar/a05m-kernel-6.6](https://github.com/Theman-Fromfar/a05m-kernel-6.6), described by its author as an A05 (A055F/M) One UI 7 Android 15 6.6 kernel source tree.

Inspection results:

- The repository contains a Linux 6.6 kernel tree and a MediaTek device-modules build tree.
- Its generic `kernel-6.6/arch/arm64/configs/gki_defconfig` enables `CONFIG_USB_GADGET=y`, `CONFIG_USB_CONFIGFS=y`, and `CONFIG_USB_CONFIGFS_MASS_STORAGE=y`.
- However, its build script does **not** simply build that generic GKI defconfig. It generates a device build configuration from `mediatek-bazel_defconfig` with overlays including `mt6768_overlay.config`, `S96818AA1.config`, and `S96818AA1_debug.config`.
- The device defconfig enables MediaTek MUSB dual-role and QMU options, but the inspected device defconfig/overlays did not explicitly show `CONFIG_USB_CONFIGFS_MASS_STORAGE`.
- The repository README describes a community/custom kernel build and instructs users to flash the resulting package. It is not an official Samsung stock-source match for firmware `A055FXXSKDZL1`.

Conclusion: this is a materially closer 6.6/Android 15/A05-family source lead than the older 4.19 source, and it confirms that the generic GKI configuration has MSC enabled. It still does **not** prove that the device-specific generated configuration or the user's stock kernel has MSC enabled. The final generated `.config` and matching stock source revision are still required. No binary, custom kernel, or flashing instructions are being used.

Repository inspected: https://github.com/Theman-Fromfar/a05m-kernel-6.6

### HONOR X6b source search

- Repeated exact-string searches for the reported kernel suffix `gcf5d6888cb1e`, firmware `JDY-L52 8.0.0.508`, and model `JDY-LX2` did not locate a matching kernel source/configuration.
- HONOR's official product/support pages confirm the JDY-LX2 model and OTG support, but OTG describes host capability and does not establish USB device-side MSC gadget support.
- A recently surfaced HONOR MediaTek utility identifies JDY-LX2 as an X6b variant on newer MagicOS 10; it concerns bootloader servicing, not the user's MagicOS 8.0 kernel source or MSC capability. It is not a reason to unlock or modify this phone.

Conclusion: the exact HONOR 4.19.191 source remains unavailable in this research pass. The kernel string reported directly by the device remains authoritative for this investigation; conflicting public device databases are not used.

### Current decision

- Samsung A05: promising 6.6 source lead; stock MSC support remains unverified.
- HONOR X6b: exact source/config not found; MSC support remains unverified.
- Do not enable, flash, root, unlock, or write to gadget interfaces on either phone.
- Keep the Android app's USB status as unverified until exact stock configuration and a supported activation path are established.
- The next useful evidence is the exact Samsung Open Source Release Center package for the installed firmware, plus the exact HONOR kernel source or an OEM-provided configuration. A runtime read-only capability check can supplement source evidence but cannot replace it.
