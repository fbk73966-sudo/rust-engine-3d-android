# Rust Engine 3D Android

Viewport 3D Bevy di Android (NativeActivity + pembungkus Java), dibuild lewat GitHub Actions.

## Ambil APK
Langsung dari **Releases** (APK, bukan zip):
https://github.com/fbk73966-sudo/rust-engine-3d-android/releases/latest/download/rust_engine_game.apk

Alternatif: tab **Actions** -> run hijau -> Artifacts `rust_engine_game-apk` (zip).
Build ulang manual: Actions -> Build APK -> Run workflow.

## Build lokal di Termux
`bash build.sh` (butuh rust, aapt2, d8, zipalign, apksigner).

## Catatan
- Nama library harus `rust_engine_game` (Cargo.toml, AndroidManifest.xml, build script).
- `debug.keystore` ikut di repo (kunci debug, password `android`), jadi tanda tangan APK
  selalu sama dan APK baru bisa menimpa versi lama tanpa uninstall.
