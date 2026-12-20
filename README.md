# Rust Engine 3D Android

Viewport 3D Bevy di Android (NativeActivity + pembungkus Java), dibuild lewat GitHub Actions.

## Ambil APK
1. Buka tab **Actions**, pilih run terbaru yang hijau.
2. Unduh artifact `rust_engine_game-apk` (zip), ekstrak, install APK-nya.
3. Build ulang manual: Actions -> Build APK -> Run workflow.

## Build lokal di Termux
`bash build.sh` (butuh rust, aapt2, d8, zipalign, apksigner).

## Catatan
- Nama library harus `rust_engine_game` (Cargo.toml, AndroidManifest.xml, build script).
- `debug.keystore` ikut di repo (kunci debug, password `android`), jadi tanda tangan APK
  selalu sama dan APK baru bisa menimpa versi lama tanpa uninstall.
