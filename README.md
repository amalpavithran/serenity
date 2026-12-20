# Serenity

A grayscale Android launcher for intentional phone use. Based on [Spartan Launcher](https://github.com/sifytul/spartan-launcher) v1.8.3 (commit `5ed81a7`), licensed under Apache 2.0. The upstream license is included in [LICENSE](LICENSE); Serenity modifies the application name, package, branding, defaults and integration.

## Features

- Text-only home screen with clock, date, favorite apps and searchable app drawer.
- App blocking, recurring schedules, daily time limits and focus sessions.
- Screen time reports, notification muting, hidden apps and custom app labels.
- Grayscale dark theme by default. Settings and app usage remain on the device.

Download the signed [APK release](https://github.com/amalpavithran/serenity/releases). Set Serenity as the default home app in Settings. Long-press an app in the drawer to add it to favorites. Configure app restrictions in Settings. Enable Android Accessibility for enforcement outside the launcher and grant display-over-apps permission for the full block screen. Usage access powers screen-time history; notification access is optional for muting notifications.

The optional word-of-the-day feature is disabled by default. Enabling it may request dictionary definitions from dictionaryapi.dev.

## Development

Use JDK 17 and Android SDK 36. Run:

```sh
./gradlew :app:assembleRelease :app:testReleaseUnitTest :app:lintRelease
```

Sign release APKs with Serenity's retained release key. Signing material is not committed. The original 0.1.0 preview's favorites and app restrictions are migrated automatically on first launch.
