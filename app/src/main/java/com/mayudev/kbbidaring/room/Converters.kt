package com.mayudev.kbbidaring.room

import androidx.room.TypeConverter
import com.google.gson.Gson

/** TypeConverter Room untuk menyimpan daftar definisi pada satu kolom JSON. */
class Converters {

    /**
     * Mengubah nullable list menjadi representasi JSON string menggunakan Gson.
     *
     * @param value Daftar definisi yang akan diserialisasi.
     * @return JSON array sebagai string.
     */
    @TypeConverter
    fun listToJsonString(value: List<String>?): String = Gson().toJson(value)

    /**
     * Membaca array JSON lama/baru menjadi List dengan urutan elemen dipertahankan.
     *
     * @param value String JSON yang tersimpan pada kolom `arti`.
     * @return Definisi dalam urutan array JSON.
     */
    @TypeConverter
    fun jsonStringToList(value: String) = Gson().fromJson(value, Array<String>::class.java).toList()
}
