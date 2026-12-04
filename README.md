# NotiLab

Android notification rewriting and forwarding lab. Current build is **M0 verification only**.

## What M0 verifies

1. After cancel + repost, tapping the rewritten notification still opens the original chat.
2. Changing the NotiLab notification channel sound in system settings changes the replayed sound.
3. On OEM ROMs (e.g. MIUI), the listener service rebinds after the process is killed when autostart is enabled.

## Install

Download the APK from the latest GitHub Release. Android 8.0+ required.

1. Install the APK.
2. Open NotiLab and grant notification access.
3. Open app details and enable autostart (needed on MIUI/HyperOS for reliable rebinding).
4. Grant notification posting permission when prompted.
5. Send a WeChat message containing `##` or `QQ邮箱提醒`.

## Sound profiles

NotiLab creates two notification channels, **普通** and **静音**. Android does not allow changing a channel's
sound from code after creation, so use the in-app buttons to open the system channel settings and set the
sound, vibration, popup and lock-screen behavior there.

## Architecture

Five Gradle modules: `core` (pure Kotlin rules), `notification` (NLS capture + rewrite), `storage`
(config snapshot), `forwarding` (platform adapters, M2), `app` (UI and assembly). See
`docs/notilab-architecture.md` in the workspace for the full specification.

## Privacy

Notifications are processed on-device. Forwarding is not enabled in M0. No notification content leaves
the device. This is a development build: the in-app diagnostic log shows full notification text and is
kept in memory only (cleared on process restart), so you can debug rules. Do not share log screenshots
containing private message content.

## License

Apache 2.0.
