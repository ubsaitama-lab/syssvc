# syssvc

Floating game overlay with a keymap engine, per-game profiles, JNI backend stub
and a gesture recorder.

## Setup

1. `./gradlew wrapper --gradle-version 8.11.1` (once) — or open in Android Studio.
2. Create a keystore:
   ```sh
   mkdir -p keystore
   keytool -genkeypair -v -keystore keystore/release.jks -alias syssvc \
     -keyalg RSA -keysize 4096 -validity 10000 -storetype JKS