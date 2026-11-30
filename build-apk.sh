#!/bin/bash
# Manual APK build without Gradle: aapt2 link -> javac -> d8 -> zip -> zipalign -> apksigner
set -e
export PATH="$HOME/jdk17/bin:$PATH"
SDK="$HOME/android-sdk"
BT="$SDK/build-tools/34.0.0"
PROJ="$HOME/chanedit"
OUT="$PROJ/app/build"
rm -rf "$OUT"
mkdir -p "$OUT/classes" "$OUT/dex"

echo "[1/6] aapt2 compile + link"
"$BT/aapt2" compile --dir "$PROJ/app/res" -o "$OUT/res.zip"
"$BT/aapt2" link -o "$OUT/app-res.apk" \
  --manifest "$PROJ/app/AndroidManifest.xml" \
  -I "$SDK/platforms/android-34/android.jar" \
  --auto-add-overlay \
  "$OUT/res.zip"

echo "[2/6] javac"
javac -encoding UTF-8 -source 8 -target 8 -nowarn \
  -cp "$SDK/platforms/android-34/android.jar" \
  -d "$OUT/classes" \
  $(find "$PROJ/core/src" "$PROJ/app/src" -name '*.java')

echo "[3/6] d8"
"$BT/d8" --min-api 26 --output "$OUT/dex" $(find "$OUT/classes" -name '*.class') >/dev/null

echo "[4/6] package"
cp "$OUT/app-res.apk" "$OUT/app-unsigned.apk"
(cd "$OUT/dex" && zip -q -X "$OUT/app-unsigned.apk" classes.dex)

echo "[5/6] zipalign"
"$BT/zipalign" -f 4 "$OUT/app-unsigned.apk" "$OUT/app-aligned.apk"

echo "[6/6] sign"
KS="$PROJ/debug.keystore"
if [ ! -f "$KS" ]; then
  keytool -genkeypair -keystore "$KS" -storepass android -keypass android \
    -alias debug -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=ChanEdit Debug, OU=Dev, O=ChanEdit, C=EG" 2>/dev/null
fi
"$BT/apksigner" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android \
  --out "$OUT/chanedit.apk" "$OUT/app-aligned.apk"
"$BT/apksigner" verify "$OUT/chanedit.apk"
echo "OK: $OUT/chanedit.apk"
ls -la "$OUT/chanedit.apk"
