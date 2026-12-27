# Loop Studio for GP-150

[Download the Android APK](https://github.com/ivanfedosiuk/OpenGP150NAMHost/releases/latest) · [MIT license](LICENSE)

Android 1.2 (build 7) • English interface • Android 9+ • arm64-v8a

Standalone USB host for a Valeton GP-150 running [OpenGP150 USB FX Loop](https://github.com/GalangKangin/OpenGP150/blob/main/docs/EXTERNAL_HOST.md). This is an independent app. No browser, PC or network connection is needed while playing.

## Play

1. Turn the pedal volume down. Enable FX Loop in Global > USB Mode. Put a USB FX Loop block before the cabinet.
2. Connect via USB OTG using a high-speed data cable. Allow USB and audio input access.
3. In **USB FX LOOP**, choose IN 1 and OUT 1 + 2. Tap **CONNECT** and check the meters. Inputs 5–6 are monitoring only.
4. In **AMP BANK**, use **FILES** to select mono 48 kHz .nam files. A single file loads immediately. For multiple files select a model from the list and tap **LOAD**. Opening the Android file picker stops audio. Reconnect if needed.
5. Check Master, then tap **OUTPUT**. Tap **MUTE** to silence the return. Tap **STOP** before leaving FX Loop mode. Keep the app in the foreground.

## Saving and recalling amps

- Adjust Gain and Master, tap **SAVE AMP**, select P001–P020, name the amp and confirm. Each slot contains an independent copy of the model and both control values.
- Tap an occupied slot for immediate recall. A change of preset can change volume. Save again to keep edits.
- Hold a slot to see its full name, replace it or delete it. Replacement and deletion require confirmation.
- The most recently active saved slot reloads at startup. USB playback always starts muted.
- Slots are local to the app. Moving the original .nam does not affect a saved copy. Uninstalling or clearing app data removes the bank.

## Pedal control

**Native USB MIDI** is the sole MIDI transport. If MIDI is silent, stop audio, unplug USB and restart the pedal before reconnecting. Open the USB FX Loop block with PARA. Turn K1 to browse saved presets followed by imported models, and press PARA to load. RX and TX show MIDI requests and responses. The offline self-test checks processing and routing without opening USB.

## Build on Windows x64

Use PowerShell 7, curl.exe and tar.exe. Extract the following official tool distributions at the repository root, preserving these directory names.

- JDK 17 in jdk-17.x, with bin/java.exe
- Android SDK platform 35 in android-35, with android.jar
- Android SDK Build Tools 35 in android-15, with aapt.exe, zipalign.exe and lib/d8.jar
- Android NDK r27d in android-ndk-r27d

Run ./Build.ps1 from the repository root. It fetches pinned NeuralAmpModelerCore and Eigen source archives, compiles the arm64 library and writes mobile/signed.apk. The first build creates a local signing key and password. Keep them private and backed up. A new key cannot update an app signed with another key.

Optional protocol test with Node.js and JDK 17 on PATH, from the repository root

    node mobile/check.cjs
    java mobile/ProtocolCheck.java

Third-party notices are in mobile/assets/licenses.txt. The offline test fixture is example_models/lstm.nam from NeuralAmpModelerCore commit 98e6836298529c130241c3a54fc990a2c841f3ec.




The LCD typeface uses the 95 glyphs in the OpenGP150 FONT_5X7 table. The font asset is licensed under GPL-3.0-only. See mobile/assets/GPL-3.0.txt and mobile/assets/FONT_5X7.rs. To regenerate the included TrueType font with Python 3 and fonttools 4.58.0, run python mobile/assets/make_font.py.

