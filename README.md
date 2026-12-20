# Serenity

A native Android launcher designed for a quieter, grayscale home screen.

- Text-only home screen with a clock, date and up to eight favorites.
- Searchable app drawer, favorite management and ordering.
- Individual app blocks, including recurring weekday schedules with overnight windows.
- Optional Android accessibility service to enforce restrictions when opening an app outside the launcher.

## Installation

Download the signed APK from [Releases](https://github.com/amalpavithran/serenity/releases). Requires Android 11 or later. Open Serenity, then choose **Settings → Set as default launcher**. Tap **Add favorite** to populate the home screen. Long-press an app to configure it, or use **Settings → Manage restrictions**.

For enforcement from notifications, links and recent apps, enable Serenity under Android Accessibility settings. On some Android devices, sideloaded apps require allowing restricted settings from the system app-info menu first. The service uses foreground package events only and does not retrieve screen contents. All settings are stored locally. Settings and Serenity itself remain accessible so restrictions can always be changed. This is a personal focus tool and can be disabled by the device owner.

## Build

Use JDK 17, Android SDK 36 and the included Gradle wrapper.

```sh
./gradlew :app:assembleRelease :app:lintRelease
```

The release build is unsigned until signed with a locally retained release key. No signing credentials are included.
