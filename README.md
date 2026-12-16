# Buka dengan Ilmu

## Membuat APK
Unggah semua file ke GitHub, buka tab **Actions** > **Buat APK** > unduh artifact **apk**.

## Uji coba dulu
Pasang APK biasa. Tanpa Device Owner, layar belum benar-benar terkunci.

## Mengaktifkan kunci penuh
Uji di HP cadangan. Cadangkan data, hapus semua akun (atau reset pabrik), aktifkan USB debugging, lalu:

    adb install app-debug.apk
    adb shell dpm set-device-owner id.keluarga.bukailmu/.AdminReceiver

Buka aplikasi dan buat PIN. Simpan PIN baik-baik: **lupa PIN = sulit dilepas**.

## Sebelum memperbarui APK
APK dari GitHub ditandatangani kunci yang bisa berbeda tiap build. Pilih
**Menu orang tua > Lepas kunci**, uninstall, baru pasang versi baru.

## Mengubah soal
Edit `app/src/main/assets/soal.txt`, format: `pertanyaan|benar|salah|salah`.

## Soal AI
Menu orang tua > Buat soal & materi (AI). Ketuk "Ambil API key di AI Studio", salin key, lalu "Tempel API key".

## Lupa PIN
Menu orang tua > Lupa PIN > masukkan kode pemulihan. Tanpa PIN dan kode: reset pabrik lewat
recovery mode (semua data di HP terhapus).

## Murojaah
Menu orang tua > Unduh paket Al-Qur'an, lalu Pilih surah hafalan.
Teks: alquran.cloud. Font: Amiri Quran.
