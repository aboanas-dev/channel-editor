# Receiver channel-file editor (Android, no Gradle)

Edits satellite receiver channel files (Sunplus db15 .bin, and .sdx). Arabic UI.

Layout
- core/src/chanedit : pure Java engine (file parsing, Arabizer, Translit, Tatweel, Categories, Cleanup, Shape, FileCheck, Update feed parsing, Editor). No Android imports.
- core/test/chanedit/TestRunner.java : plain-Java tests, no JUnit.
- app/src, app/res, app/AndroidManifest.xml : the Android UI (MainActivity).
- build-apk.sh : manual build (aapt2, javac, d8, zipalign, apksigner).

Requirements: JDK 17, Android SDK with platforms/android-34 and build-tools/34.0.0.

Run the tests:
  javac -encoding UTF-8 -d /tmp/cc core/src/chanedit/*.java core/test/chanedit/*.java
  java -Dfile.encoding=UTF-8 -cp /tmp/cc chanedit.TestRunner

Build the APK:
  Edit SDK and PROJ at the top of build-apk.sh (they point to $HOME/android-sdk and $HOME/chanedit), then run ./build-apk.sh.
  Output: app/build/chanedit.apk. The script makes its own debug.keystore on first run (not included, do not commit one).

Footer in the app: "Developed by Abo Anas" with a WhatsApp icon.

v23: the optional channel-files list now reads the mirrored manifest in our own repo (aboanas-dev/channel-editor), which keeps only base and files[]; versionCode 23.
v22: own visual identity (ink/copper/turquoise, chamfered plates, signal-lock motion, wave progress), extra cleanup tools (scrambled, duplicates, adult), sort by name and by satellite, HD/SD/favourite filters, kashida modes with live preview, beautify, move-to-number, pre-save summary, file-type check, and two optional network features: an update check on open (GitHub releases of this repo, prompt + system download) and a manual "bring channel files" button. The app declares INTERNET for those two only; everything else works offline and no data about the user is sent.
Tests include an arabize coverage test on a real 895-channel file: 884 of 884 Latin names get an Arabic rendering, and the build fails if coverage drops below the recorded baseline.
Not run on an emulator or tested on a device by the engine author; the user ran earlier builds on his phone.
