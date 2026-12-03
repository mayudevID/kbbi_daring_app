package com.mayudev.kbbidaring

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/**
 * Titik masuk proses Android yang mengaktifkan pembuatan komponen Hilt.
 *
 * [HiltAndroidApp] menyiapkan akar dependency graph pada komponen berumur
 * aplikasi. Android membuat objek ini sebelum Activity, lalu manifest
 * mendaftarkannya sebagai kelas Application. Objek ini tidak menggantikan
 * lifecycle setiap Activity dan tidak berisi inisialisasi layar.
 */
@HiltAndroidApp
class KbbiDaringApplication : Application()
