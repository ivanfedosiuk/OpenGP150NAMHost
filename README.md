# Loop Studio for GP-150

[Download the Android APK](https://github.com/ivanfedosiuk/OpenGP150NAMHost/releases/latest) · [MIT license](LICENSE)

Android 1.3 • English interface • Android 9+ • arm64-v8a

Standalone USB host for a Valeton GP-150 running [OpenGP150 USB FX Loop](https://github.com/GalangKangin/OpenGP150/blob/main/docs/EXTERNAL_HOST.md). This is an independent app. No browser, PC or network connection is needed while playing.

## Play

1. Turn the pedal volume down. Enable FX Loop in Global → USB Mode and insert a USB FX Loop block before the cabinet.
2. Connect via USB OTG using a high-speed data cable. Allow USB and audio input access.
3. Choose IN 1 and OUT 1 + 2. Tap **Connect USB · muted** and check the meters. Inputs 5–6 are monitoring only.
4. Use **Files** to select mono 48 kHz .nam files, then **Load**. Choosing files stops audio. Reconnect if needed.
5. Tap **Enable output** and raise Master slowly. Stop immediately if there is feedback. Keep the app in the foreground and tap **STOP** before leaving FX Loop mode.

Master is saved locally, including changes from the pedal while muted. Reconnecting always starts muted. Check the saved level before enabling output.

## Pedal control

Enable **Pedal control** before connecting. **Native USB** is the default. It shares the audio connection and reads the MIDI endpoint in the native USB loop. If no host requests arrive, the app sends one read-only firmware query. Use **Copy MIDI diagnostics** to inspect received bytes and request and reply counters. **Auto** tries Android MIDI first, then Direct USB if no requests arrive within 2.5 seconds of opening the MIDI ports. Open the USB FX Loop block on the pedal with PARA. RX counts recognized requests and TX counts replies sent. If no counters appear, stop audio, select Android or Direct USB manually, then reconnect. The app handles the OpenGP150 external host SysEx messages for browsing models, Gain and Master. The offline self-test checks model processing and routing without opening USB. The USB block setting is not a measurement of total latency. USB host support depends on the phone and kernel.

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



