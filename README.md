# Rust Engine IDE (Android)

IDE Android untuk proyek Rust + Bevy: editor kode, file tree, manajemen proyek, panel log,
dan viewport 3D Bevy (proses terpisah). Paket: `com.rsedit`.

## Ambil APK
Langsung dari Releases:
https://github.com/fbk73966-sudo/rust-engine-3d-android/releases/latest/download/rust_engine_ide.apk

Alternatif: tab Actions -> run hijau -> Artifacts `rust_engine_ide-apk` (zip).

## Struktur
- `java/com/rsedit/` : IDE (MainActivity, ViewportActivity, ProjectManager, Highlighter)
- `src/lib.rs`, `Cargo.toml` : viewport 3D Bevy (`librust_engine_game.so`)
- `assets/template/` : template proyek baru
- `build.sh` (Termux) dan `build_ci.sh` (GitHub Actions)

## Tahap
1. [selesai] Kerangka IDE: editor, file tree, proyek, log, buka viewport
2. Viewport: muat model .glb, kamera, kirim data dari IDE
3. Tombol Build/Run: toolchain Rust terbundel di HP + log compiler
