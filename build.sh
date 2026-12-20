#!/data/data/com.termux/files/usr/bin/bash
# Build APK "Rust Engine IDE" langsung di Termux.
# Alur: cargo (Rust -> .so viewport) -> aapt2 (manifest + assets -> apk) -> javac + d8 (Java -> dex)
#       -> zip -> zipalign -> apksigner.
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
export RUSTFLAGS="${RUSTFLAGS:-} -C link-arg=-L/system/lib64"
export CARGO_BUILD_JOBS="${CARGO_BUILD_JOBS:-2}"
cargo build --release --lib

rm -rf "$OUT"
mkdir -p "$OUT/classes" "$OUT/stage/lib/arm64-v8a"

echo "[2/7] aapt2 link: manifest + assets -> base.apk"
aapt2 link -o "$OUT/base.apk" -I "$ANDROID_JAR" \
  --manifest AndroidManifest.xml -A assets \
  --min-sdk-version 26 --target-sdk-version 29 \
  --version-code 1 --version-name 0.2

echo "[3/7] javac: semua .java -> .class"
javac --release 8 -classpath "$ANDROID_JAR" -d "$OUT/classes" \
  $(find java -name '*.java')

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
    -alias key -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Rust Engine IDE"
fi
apksigner sign --ks "$KEYSTORE" --ks-pass pass:android --key-pass pass:android \
  --out "$OUT/rust_engine_ide.apk" "$OUT/app.aligned.apk"

echo
echo "SELESAI: $OUT/rust_engine_ide.apk"
if cp "$OUT/rust_engine_ide.apk" /sdcard/Download/ 2>/dev/null; then
  echo "Disalin ke /sdcard/Download/rust_engine_ide.apk"
else
  echo "Jalankan 'termux-setup-storage' sekali, lalu salin APK ke /sdcard/Download/."
fi
