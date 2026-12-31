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


## Third Samsung source investigation (2026-12-30)

### Official source-package route identified, archive not yet verified

A public A05 kernel-build guide identifies Samsung's Open Source Release Center as the source for an archive named `SM-A055F_15_Opensource.zip`, containing `Kernel.tar.gz`. Its extraction script expects that archive and extracts the Samsung kernel workspace. This is a useful acquisition lead for the Android 15 A055F source, but the guide is third-party documentation: this investigation did not retrieve the archive from Samsung, verify its release identifier, or establish that it corresponds to firmware `A055FXXSKDZL1`. Do not label it an exact firmware match until the archive's own metadata and source revision are checked.

Reference guide: https://github.com/Boopy75/Docker-Samsung-A05-SM-A055F

### Re-check of the community 6.6 candidate

The repository's generic GKI defconfig explicitly enables:
- `CONFIG_USB_GADGET=y`
- `CONFIG_USB_CONFIGFS=y`
- `CONFIG_USB_CONFIGFS_MASS_STORAGE=y`

This is generic GKI configuration only. The candidate's build script generates the device build from a separate MediaTek base defconfig and overlays, then runs the vendor kernel build. The generic GKI lines cannot be treated as the final device configuration. The generated final `.config` is not checked into the inspected repository, and the exact stock firmware source is still not verified. Therefore the A05 candidate remains inconclusive for MSC.

### New MediaTek implementation warning

A separate MediaTek ConfigFS mass-storage workaround report describes firmware where:
- the USB gadget HAL owns ConfigFS function-link creation;
- the HAL does not accept `mass_storage` as a supported USB configuration;
- ordinary app or shell access cannot create the required gadget links;
- the workaround relies on root, ptrace injection into the HAL, and direct UDC/configfs manipulation.

This is not evidence that either target phone has the same restriction. It is, however, strong reason not to build an app around guessed ConfigFS writes, property changes, or HAL interference. USB Flash Mobile will not use ptrace injection, kill the USB HAL, or attempt root-only gadget manipulation as a normal activation strategy.

Reference case study: https://github.com/rutorrent/mtk-configfs-mass-storage-fix

### Current Samsung decision

The next decisive source step is to obtain the Samsung archive from the official Open Source Release Center and verify its internal release/build metadata before inspecting its generated device configuration and USB gadget HAL implementation. If that archive cannot be matched to `A055FXXSKDZL1`, it remains a family-level reference only. Runtime inspection remains read-only. No kernel flashing, root procedure, or USB-mode modification is authorised or required for this research.


## Fourth Samsung source investigation (2026-12-30)

### The A05 source archive lead is not an exact firmware match

Inspected the build scripts and configuration in `Boopy75/Docker-Samsung-A05-SM-A055F` rather than relying only on its README.

- The repository's extraction script expects an archive named `SM-A055F_15_Opensource.zip` containing `Kernel.tar.gz`.
- Its build script explicitly sets `BUILD_NUMBER=A055FXXSHDZF1` and expects kernel identity `6.6.89-android15-8-abA055FXXSHDZF1-4k`.
- Its README likewise states it was built against firmware `A055FXXSHDZF1` and kernel 6.6.89.
- The user's installed firmware is `A055FXXSKDZL1`, and the device itself reports kernel `6.6.127-android15-8-abA055FXXSKDZL1-4k`.

Therefore, this guide confirms a practical way to obtain and build an A055F Android 15 Samsung source archive, but the source/build evidence it documents is for an earlier firmware/kernel revision. The archive name alone does not prove that its contents match the user's current build. It is a family-level reference only.

The guide's custom build also requires boot-image repacking and its documented deployment procedure includes bootloader unlocking/root-related modifications. None of those procedures are part of USB Flash Mobile's approved investigation and must not be followed for this project.

### What the candidate's config actually establishes

The guide's added `docker.config` does not enable or disable USB Mass Storage; it changes Linux namespace and networking options. It does not provide a final generated `.config` or a direct MSC verification. Consequently, it cannot answer whether the stock A055FXXSKDZL1 kernel has `CONFIG_USB_CONFIGFS_MASS_STORAGE` enabled.

### Updated decision

- Samsung source archive route: identified, but exact current-firmware source remains unverified.
- Closest documented A05 Android 15 source/build evidence inspected here: 6.6.89 / `A055FXXSHDZF1`, not the user's 6.6.127 / `A055FXXSKDZL1`.
- No evidence yet proves MSC is enabled in the user's stock Samsung kernel or that Samsung's USB gadget HAL permits an app-controlled MSC configuration.
- Do not unlock, root, flash, repack, or alter USB configuration based on this source lead.


## Fifth Samsung source investigation (2026-12-31)

### Confirmed installed firmware identity

Samsung's device update page lists Galaxy A05 (SM-A055F) build `A055FXXSKDZL1` as Android 15, released 2026-12-10, with security patch level 2026-11-05. This independently confirms the firmware build reported by the user's phone. A separate firmware metadata listing reports the same build's kernel as `6.6.127-android15-8-abA055FXXSKDZL1-4k`, also matching the user's diagnostic output.

References:
- Samsung device update page: https://doc.samsungmobile.com/SM-A055F/028197231124/wel.html
- Firmware metadata (secondary source): https://samfrew.com/download/Galaxy__A05__/huhg/XFA/A055FXXSKDZL1/A055FOJMKDZL1

### Exact source archive remains unverified

The Samsung Open Source Release Center search URL for SM-A055F was not accessible to this research client. The third-party build guide's archive name `SM-A055F_15_Opensource.zip` and extraction script therefore remain an acquisition lead only. No Samsung archive bytes, archive release identifier, embedded kernel source revision, generated `.config`, or gadget HAL implementation for `A055FXXSKDZL1` has been obtained.

The build guide is explicitly tied to `A055FXXSHDZF1` / kernel 6.6.89, whereas the user's device is `A055FXXSKDZL1` / kernel 6.6.127. Do not use its build output or assume its configuration applies to the user's phone.

### Investigation outcome and next safe step

- The exact stock firmware identity is now independently confirmed.
- The official Samsung source package for that exact build is still not downloaded or verified.
- The installed kernel's MSC Kconfig state and Samsung USB gadget HAL policy remain unknown.
- Continue only with source acquisition and static inspection. Do not unlock, root, flash, repack boot images, write ConfigFS/sysfs, change USB properties, or ask the user to test the TV.
- If the official archive is not publicly retrievable or its revision cannot be matched, record that limitation rather than substituting an older community kernel.


## Sixth Samsung source investigation (2026-12-31)

### Official firmware identity reconfirmed

Samsung's own update page currently lists build `A055FXXSKDZL1` for SM-A055F on Android 15, with release date 2026-12-16 for the page's region variant and security patch 2026-11-05. The user's build identity remains consistent with this. Third-party firmware metadata reports kernel `6.6.127-android15-8-abA055FXXSKDZL1-4k`; treat that as corroboration, with the device's own diagnostic as primary evidence.

Reference: https://doc.samsungmobile.com/SM-A055F/028198231124/wel.html

### Samsung Open Source Release Center: access limitation

Attempted to open Samsung's public search endpoint for `SM-A055F` (`https://opensource.samsung.com/uploadSearch?searchValue=SM-A055F`). The research client could not retrieve the page. Searches did not surface a publicly indexed Samsung source archive or a source-release identifier tied to `A055FXXSKDZL1`.

Therefore no claim is made that the matching archive has been obtained. The previously identified filename `SM-A055F_15_Opensource.zip` is still only a third-party guide's expected filename, not verified archive metadata.

### Re-inspection of the third-party A05 build guide

Fetched and read the guide's actual `scripts/01-extract-source.sh`, `scripts/04-build-kernel.sh`, `configs/docker.config`, and README.

- The extraction script opens the supplied ZIP and extracts the member named exactly `Kernel.tar.gz`. It does not verify a Samsung source-release ID or compare the archive to the installed firmware.
- The build script generates its device build config from `mediatek-bazel_defconfig` with overlays `mt6768_overlay.config S96818AA1.config S96818AA1_debug.config docker.config`.
- It explicitly stamps `BUILD_NUMBER=A055FXXSHDZF1` and expects kernel identity `6.6.89-android15-8-abA055FXXSHDZF1-4k`.
- The included `docker.config` changes container-related namespace/network options; it does not set `CONFIG_USB_CONFIGFS_MASS_STORAGE`.
- The guide states that its workflow unlocks the bootloader, roots with Magisk, disables AVB, repacks and flashes boot images. Its README warns that custom binaries normally trip the Samsung Knox warranty fuse, which stock restoration does not reset.

This confirms the guide is not a safe or exact source/build recipe for the user's current firmware and does not answer the MSC question. Do not run its build/flash procedure for USB Flash Mobile.

### Kernel source search result

A GitHub code search for `CONFIG_USB_CONFIGFS_MASS_STORAGE` within `Theman-Fromfar/a05m-kernel-6.6` returned no matching indexed file. This does not prove the option is disabled; it means the repository search did not provide the missing final device `.config` evidence.

### Decision and next step

The official source portal is currently inaccessible to this research path, and no exact source archive or final configuration for `A055FXXSKDZL1` has been verified. The responsible next step is to obtain the archive directly from Samsung Open Source Release Center (search model `SM-A055F`) and inspect its release metadata locally before extracting or analysing it. The archive itself is source material only; no phone firmware, boot image, or kernel binary is needed for static Kconfig inspection.

Until that exact source is available:
- Samsung stock MSC support and Samsung USB gadget HAL policy remain unknown.
- Do not substitute the 6.6.89 community build or generic GKI defconfig.
- Do not root, unlock, flash, disable AVB, alter USB properties, or write ConfigFS/sysfs.
- Continue keeping the app's MSC status unverified.
