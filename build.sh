#!/data/data/com.termux/files/usr/bin/bash
# Build APK "Rust Engine Game" langsung di Termux.
# Alur sama dengan halaman_cahaya yang sudah terbukti jalan:
# cargo -> aapt2 -> javac + d8 -> zip -> zipalign -> apksigner.
set -euo pipefail
cd "$(dirname "$0")"

LIB=rust_engine_game
OUT=build
KEYSTORE=debug.keystore

ANDROID_JAR="${ANDROID_JAR:-$PREFIX/share/aapt/android.jar}"
if [ ! -f "$ANDROID_JAR" ]; then
  echo "android.jar tidak ketemu di: $ANDROID_JAR"
  echo "Set dulu:  export ANDROID_JAR=/path/ke/android.jar"
  exit 1
fi

echo "[1/7] Compile Rust -> lib${LIB}.so"
# -L/system/lib64: supaya linker nemu libandroid.so dan liblog.so milik sistem.
export RUSTFLAGS="${RUSTFLAGS:-} -C link-arg=-L/system/lib64"
# Hemat RAM HP. Naikkan kalau kuat:  CARGO_BUILD_JOBS=4 bash build.sh
export CARGO_BUILD_JOBS="${CARGO_BUILD_JOBS:-2}"
cargo build --release --lib

rm -rf "$OUT"
mkdir -p "$OUT/classes" "$OUT/stage/lib/arm64-v8a"

echo "[2/7] aapt2 link: AndroidManifest.xml -> base.apk"
aapt2 link -o "$OUT/base.apk" -I "$ANDROID_JAR" \
  --manifest AndroidManifest.xml \
  --min-sdk-version 26 --target-sdk-version 29 \
  --version-code 1 --version-name 0.1

echo "[3/7] javac: MainActivity.java -> .class"
javac --release 8 -classpath "$ANDROID_JAR" -d "$OUT/classes" \
  java/com/rustengine/game/MainActivity.java

echo "[4/7] d8: .class -> classes.dex"
d8 --lib "$ANDROID_JAR" --release --output "$OUT/stage" \
  $(find "$OUT/classes" -name '*.class')

echo "[5/7] Masukkan classes.dex + lib${LIB}.so ke apk"
cp "target/release/lib${LIB}.so" "$OUT/stage/lib/arm64-v8a/"
cp "$OUT/base.apk" "$OUT/app.unaligned.apk"
( cd "$OUT/stage" && zip -q -r ../app.unaligned.apk classes.dex lib )

echo "[6/7] zipalign"
zipalign -f -p 4 "$OUT/app.unaligned.apk" "$OUT/app.aligned.apk"

echo "[7/7] apksigner (tanda tangan debug)"
if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -keystore "$KEYSTORE" -storepass android -keypass android \
    -alias key -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Rust Engine Game"
fi
apksigner sign --ks "$KEYSTORE" --ks-pass pass:android --key-pass pass:android \
  --out "$OUT/rust_engine_game.apk" "$OUT/app.aligned.apk"

echo
echo "SELESAI: $OUT/rust_engine_game.apk"
if cp "$OUT/rust_engine_game.apk" /sdcard/Download/ 2>/dev/null; then
  echo "Disalin ke /sdcard/Download/rust_engine_game.apk, buka lewat file manager untuk install."
else
  echo "Jalankan 'termux-setup-storage' sekali, lalu salin APK ke /sdcard/Download/."
fi
