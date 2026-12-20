#!/bin/bash
# Builds a signed, installable APK without Gradle (lightweight for phone builds).
set -e

export ANDROID_HOME=/opt/android-sdk
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-arm64
export PATH="$JAVA_HOME/bin:$PATH"
export QEMU_LD_PREFIX=/opt/amd64-sysroot

BT="$ANDROID_HOME/build-tools/34.0.0"
ANDROID_JAR="$ANDROID_HOME/platforms/android-34/android.jar"
APP_DIR="/root/projects/my-app/android-prayer"
OUT_DIR="/root/projects/my-app/build"
WORK="/tmp/opencode/prayer-build"

rm -rf "$WORK"
mkdir -p "$WORK/gen" "$WORK/classes" "$WORK/dex" "$OUT_DIR"

echo "[1/7] Compiling resources..."
qemu-x86_64-static "$BT/aapt2" compile --dir "$APP_DIR/res" -o "$WORK/compiled.flata"

echo "[2/7] Linking manifest and resources..."
qemu-x86_64-static "$BT/aapt2" link \
  -o "$WORK/base.apk" \
  -I "$ANDROID_JAR" \
  --manifest "$APP_DIR/AndroidManifest.xml" \
  -R "$WORK/compiled.flata" \
  -A "$APP_DIR/assets" \
  --auto-add-overlay \
  --java "$WORK/gen" \
  --min-sdk-version 21 \
  --target-sdk-version 34

echo "[3/7] Compiling Java sources..."
find "$APP_DIR/src" "$WORK/gen" -name '*.java' > "$WORK/sources.txt"
javac --release 8 -encoding UTF-8 -classpath "$ANDROID_JAR" -d "$WORK/classes" @"$WORK/sources.txt"

echo "[4/7] Converting classes to DEX..."
find "$WORK/classes" -name '*.class' > "$WORK/classlist.txt"
"$BT/d8" --lib "$ANDROID_JAR" --min-api 21 --output "$WORK/dex" @"$WORK/classlist.txt"

echo "[5/7] Packaging and aligning..."
(cd "$WORK/dex" && zip -q "$WORK/base.apk" classes.dex)
qemu-x86_64-static "$BT/zipalign" -f 4 "$WORK/base.apk" "$WORK/aligned.apk"

echo "[6/7] Signing..."
if [ ! -f "$OUT_DIR/prayer.jks" ]; then
  keytool -genkeypair \
    -keystore "$OUT_DIR/prayer.jks" \
    -storepass prayer12345 -keypass prayer12345 \
    -alias prayer -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Prayer Times, OU=Mobile, O=Flash, L=NA, S=NA, C=DZ" \
    -noprompt > /dev/null 2>&1
fi
"$BT/apksigner" sign \
  --ks "$OUT_DIR/prayer.jks" \
  --ks-pass pass:prayer12345 \
  --key-pass pass:prayer12345 \
  --v1-signing-enabled true --v2-signing-enabled true \
  --out "$OUT_DIR/PrayerTimes.apk" "$WORK/aligned.apk"

echo "[7/7] Verifying..."
"$BT/apksigner" verify --verbose "$OUT_DIR/PrayerTimes.apk"
ls -lh "$OUT_DIR/PrayerTimes.apk"
echo "BUILD_OK"
