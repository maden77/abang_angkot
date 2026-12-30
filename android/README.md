# Abang Angkot Travel — Android (Kotlin + Jetpack Compose)

Game narik angkot endless-driver: jemput penumpang, turunkan di halte tujuan,
hindari rintangan, kumpulkan koin, dan jaga bensin. Dibangun dengan **Kotlin**,
**Jetpack Compose**, dan `Canvas`, memakai seluruh aset gambar dari repo `abang_angkot`.

## Fitur
- 4 jalur; kontrol swipe maupun tombol layar: **◀ ▶**, **GAS**, **REM**, **KLAKSON**.
- Angkut penumpang (kapasitas 8) dan turunkan di halte PASAR / STASIUN / KAMPUS / MALL.
- Klakson Tin-Tin & Telolet (sintesis `AudioTrack`, tanpa file audio tambahan).
- Rintangan: lobang, cone, gerobak bakso, motor, mobil; pickup bensin & koin emas.
- 4 warna/trayek angkot + Garasi upgrade (Mesin, Tangki, Klakson, Suspensi).
- Dompet, rekor, dan upgrade tersimpan di `SharedPreferences`.

## Struktur
```
app/src/main/
  java/com/angkottravel/game/
    MainActivity.kt   — host Compose
    GameScreen.kt     — Canvas render + overlay HUD/menu/garasi/game-over
    GameEngine.kt     — logika permainan, spawner, tabrakan, ekonomi
    SoundEffects.kt   — efek suara sintesis
  res/drawable/       — seluruh sprite & latar dari aset repo
  res/values/strings.xml
```

## Build
Prasyarat: JDK 17, Android SDK Platform 34, Build-Tools 34.0.0, Gradle 8.7.

```bash
./gradlew assembleDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk` (minSdk 24 / Android 7.0+).

## Build otomatis (GitHub Actions)
Setiap push ke `main` yang menyentuh `android/**` atau file workflow ini otomatis menjalankan `.github/workflows/android.yml` tanpa dispatch manual. Workflow mem-build `assembleDebug` dan mengunggah artifact `app-debug-apk`.

Pasang ke HP/emulator:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Atau buka folder ini di **Android Studio** (JDK 17) lalu tekan **Run ▶**.

## Kontrol
- Layar: tombol ◀/▶ pindah jalur, tahan GAS/REM, tap KLAKSON.
- Gestur geser horizontal juga memindahkan jalur.
