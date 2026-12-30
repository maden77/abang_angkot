# abang_angkot

Aset dan game **Abang Angkot — Travel Edition**.

- `android/` — proyek game Android native: **Kotlin + Jetpack Compose + Canvas** (buildable, sudah jadi `app-debug.apk`).
  - Build: `cd android && ./gradlew assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk` (minSdk 24).
- Root folder berisi sprite/latar aset (`sprite_*.png`, `penumpang_*.png`, `sheet_*.png`, `bg_jalan_kota.jpg`) dan arsip zip lama.

## Kontrol
Tombol layar ◀ ▶ pindah jalur, tahan GAS/REM, KLAKSON (Tin-Tin/Telolet); geser horizontal juga mengganti jalur.
