#!/usr/bin/env bash
# Bangun APK di GitHub Actions (.so sudah dicompile oleh cargo-ndk di langkah sebelumnya).
set -euo pipefail
cd "$(dirname "$0")"

LIB=rust_engine_game
OUT=build
KEYSTORE=debug.keystore
SO="target/aarch64-linux-android/release/lib${LIB}.so"
[ -f "$SO" ] || { echo "ERROR: $SO tidak ada"; exit 1; }

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}}"
BT="$(ls -d "$SDK"/build-tools/* | sort -V | tail -n1)"
ANDROID_JAR="$(ls -d "$SDK"/platforms/android-*/android.jar | sort -V | tail -n1)"
echo "build-tools: $BT"
echo "android.jar: $ANDROID_JAR"
export PATH="$BT:$PATH"

rm -rf "$OUT"
mkdir -p "$OUT/classes" "$OUT/stage/lib/arm64-v8a"

echo "[1/6] aapt2 link"
aapt2 link -o "$OUT/base.apk" -I "$ANDROID_JAR" \
  --manifest AndroidManifest.xml \
  --min-sdk-version 26 --target-sdk-version 29 \
  --version-code 1 --version-name 0.1

echo "[2/6] javac"
javac --release 8 -classpath "$ANDROID_JAR" -d "$OUT/classes" \
  java/com/rustengine/game/MainActivity.java

echo "[3/6] d8"
d8 --lib "$ANDROID_JAR" --release --output "$OUT/stage" \
  $(find "$OUT/classes" -name '*.class')

echo "[4/6] Masukkan classes.dex + lib${LIB}.so"
cp "$SO" "$OUT/stage/lib/arm64-v8a/"
cp "$OUT/base.apk" "$OUT/app.unaligned.apk"
( cd "$OUT/stage" && zip -q -r ../app.unaligned.apk classes.dex lib )

echo "[5/6] zipalign"
zipalign -f -p 4 "$OUT/app.unaligned.apk" "$OUT/app.aligned.apk"

echo "[6/6] apksigner"
if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -keystore "$KEYSTORE" -storepass android -keypass android \
    -alias key -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Rust Engine Game"
fi
apksigner sign --ks "$KEYSTORE" --ks-pass pass:android --key-pass pass:android \
  --out "$OUT/rust_engine_game.apk" "$OUT/app.aligned.apk"

echo "SELESAI: $OUT/rust_engine_game.apk"
