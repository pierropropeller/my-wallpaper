# MollyDrop

Personal Android app that rotates wallpapers on a weekly schedule and provides a charging screensaver.

- **Sets**: a home-screen wallpaper + a lock-screen wallpaper (portrait). Originals are copied as-is and never cropped; a 3×3 alignment picks which part shows.
- **Weekly schedule**: Monday–Sunday, separately for light and dark mode (picked from the system theme).
- **Screensaver** (Android "Screen saver" / Daydream, shown while charging): digital clock, quotes, countdowns. Background can follow today's lock screen, home screen, a custom image, or black.
- **Settings**: kill switches for every feature, daily switch time, activity log.

## Build

Push to `main` and GitHub Actions builds `MollyDrop.apk` and attaches it to the `latest` release.
Locally: open in Android Studio, or `./gradlew assembleRelease`.

The release build is signed with `app/debug.keystore` (a throwaway key committed on purpose) so new builds install over old ones.

## How the wallpaper changes

A WorkManager job runs every 15 minutes and only changes the wallpaper when the day, the light/dark mode or the schedule changed. While the app process is alive, a theme switch is picked up immediately.

## Set the screensaver

System Settings → Display → Screen saver → MollyDrop (or use the button in the 屏保 tab).
