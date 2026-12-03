package com.mayudev.kbbidaring.room

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entity Room untuk tabel `kosakata` yang menyimpan snapshot hasil pencarian.
 * Primary key integer dibuat otomatis oleh Room saat nilai baru `0` disisipkan.
 * Field `arti` menggunakan [Converters] agar daftar tetap disimpan sebagai JSON
 * pada kolom yang sama seperti format database versi 1.
 *
 * @property id Kunci baris lokal yang dipakai sebagai argumen detail.
 * @property vocab Query asal yang dimasukkan pengguna.
 * @property lema Bentuk lema/headword kanonis yang disimpan untuk arsip.
 * @property arti Daftar definisi berurutan yang diserialisasi oleh TypeConverter.
 */
@Entity
data class Kosakata(
    /** ID baris; nilai nol meminta Room membuat ID berikutnya. */
    @PrimaryKey(autoGenerate = true)
    val id: Int,
    val vocab: String,
    val lema: String,
    val arti: List<String>
)
