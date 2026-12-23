#!/data/user/0/ai.antigem/files/usr/bin/bash
# Builds a signed, installable APK without Gradle (works on-device in AntiGem).
set -euo pipefail

APP_DIR="$(cd "$(dirname "$0")" && pwd)"
OUT_DIR="$APP_DIR/build"
KEYSTORE="${PRAYER_KEYSTORE:-$OUT_DIR/prayer.jks}"

# Locate android.jar (override with ANDROID_JAR if needed).
ANDROID_JAR="${ANDROID_JAR:-}"
if [ -z "$ANDROID_JAR" ]; then
  for cand in \
    "${TMPDIR:-/tmp}/platform/android-37.2/android.jar" \
    "$HOME/projects/zakat-apk/android.jar"; do
    if [ -f "$cand" ]; then ANDROID_JAR="$cand"; break; fi
  done
fi
if [ -z "$ANDROID_JAR" ] || [ ! -f "$ANDROID_JAR" ]; then
  echo "ERROR: android.jar not found; set ANDROID_JAR=/path/to/android.jar" >&2
  exit 1
fi

for tool in aapt2 javac d8 apksigner zip; do
  if ! command -v "$tool" >/dev/null 2>&1; then
    echo "ERROR: required tool '$tool' not found in PATH" >&2
    exit 1
  fi
done

# Never generate a new signing key: Guard.java checks the original certificate.
if [ ! -f "$KEYSTORE" ]; then
  echo "ERROR: signing keystore not found at $KEYSTORE" >&2
  echo "       Put the original prayer.jks there (or set PRAYER_KEYSTORE=/path/to/prayer.jks)." >&2
  echo "       A new key must NOT be generated: the app signature guard would reject it." >&2
  exit 1
fi

VERSION="$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' "$APP_DIR/AndroidManifest.xml" | head -n1)"
if [ -z "$VERSION" ]; then
  echo "ERROR: could not read versionName from AndroidManifest.xml" >&2
  exit 1
fi

WORK_BASE="${TMPDIR:-$HOME/.cache}"
mkdir -p "$WORK_BASE" "$OUT_DIR"
WORK="$(mktemp -d "$WORK_BASE/prayer-build.XXXXXX")"
trap 'rm -rf "$WORK"' EXIT
mkdir -p "$WORK/gen" "$WORK/classes" "$WORK/dex"

echo "[1/7] Compiling resources..."
aapt2 compile --dir "$APP_DIR/res" -o "$WORK/compiled.flata"

echo "[2/7] Linking manifest and resources..."
aapt2 link \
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
d8 --lib "$ANDROID_JAR" --min-api 21 --output "$WORK/dex" @"$WORK/classlist.txt"

echo "[5/7] Packaging and aligning..."
(cd "$WORK/dex" && zip -q "$WORK/base.apk" classes.dex)
SIGN_INPUT="$WORK/base.apk"
if command -v zipalign >/dev/null 2>&1; then
  zipalign -f 4 "$WORK/base.apk" "$WORK/aligned.apk"
  SIGN_INPUT="$WORK/aligned.apk"
else
  echo "WARNING: zipalign not found; signing without alignment." >&2
fi

echo "[6/7] Signing..."
SIGN_ARGS=(--ks "$KEYSTORE" --v1-signing-enabled true --v2-signing-enabled true)
if [ -n "${KEY_ALIAS:-}" ]; then
  SIGN_ARGS+=(--ks-key-alias "$KEY_ALIAS")
fi
if [ -n "${PRAYER_KS_PASS:-}" ]; then
  SIGN_ARGS+=(--ks-pass "pass:$PRAYER_KS_PASS")
  SIGN_ARGS+=(--key-pass "pass:${PRAYER_KEY_PASS:-$PRAYER_KS_PASS}")
elif [ -n "${PRAYER_KEY_PASS:-}" ]; then
  SIGN_ARGS+=(--key-pass "pass:$PRAYER_KEY_PASS")
fi
OUT_APK="$OUT_DIR/PrayerTimes-v$VERSION.apk"
apksigner sign "${SIGN_ARGS[@]}" --out "$OUT_APK" "$SIGN_INPUT"

echo "[7/7] Verifying..."
apksigner verify --verbose "$OUT_APK"
ls -lh "$OUT_APK"
echo "BUILD_OK"
