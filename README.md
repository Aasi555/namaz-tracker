# Namaz Tracker — Android prototype

Offline Android 8+ prayer tracker. Counts estimated Ruku movements and records user-confirmed prayers. No account, camera, location or network permission.

## Install
Open Actions > Build Namaz Tracker APK > successful run > NamazTracker-debug-apk. Download the ZIP, extract app-debug.apk and open it on Android. Debug-signed personal-use build.

## Use
Select Fajr (2), Dhuhr (4), Asr (4), Maghrib (3), Isha (4) or extra (1–8). Choose Sequence, Simple or Manual. Secure the phone in a snug upper-body pocket, allow five seconds for placement, two seconds for upright calibration and another moment for arming. Test outside prayer first. Sequence mode estimates Ruku and skips two possible Sajdah cycles; it is not a validated posture classifier. Simple mode counts qualifying bends. Adjust counts manually and confirm completion at the end. Sensor counts do not establish religious validity. Dashboard shows five daily prayers, 17 Fard Rakats, streaks and date-based history. CSV export is available; uninstalling or clearing data deletes local records. Background tracking may be interrupted by battery optimization. Optional vibration is off by default.

## Build
JDK 17, Gradle 8.9, Android SDK 35. Run bash tests/run.sh and gradle :app:assembleDebug. Synthetic tests do not establish real-device accuracy.
