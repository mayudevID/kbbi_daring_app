package com.mayudev.kbbidaring.dictionary

import com.mayudev.kbbidaring.model.MainModel
import com.mayudev.kbbidaring.room.Kosakata
import javax.inject.Inject

/**
 * Membentuk snapshot arsip dari hasil kamus sebelum record dikirim ke Room.
 *
 * Kelas tanpa state ini memisahkan aturan pemetaan model domain ke entity
 * database dari repository. Daftar definisi disalin agar perubahan pada daftar
 * sumber setelah pemetaan tidak mengubah snapshot arsip.
 */
class ArchivePersistence @Inject constructor() {
    /**
     * Mengubah hasil kamus menjadi entity baru yang siap disisipkan oleh DAO.
     * ID `0` mempertahankan perilaku auto-generate Room; kata yang ditampilkan
     * mempertahankan query asli sementara lema menggunakan headword kanonis.
     *
     * @param result Hasil domain yang akan diarsipkan.
     * @return Snapshot [Kosakata] dengan daftar definisi tersalin.
     */
    fun snapshot(result: MainModel): Kosakata = Kosakata(
        id = 0,
        vocab = result.originalQuery,
        lema = result.canonicalHeadword,
        arti = result.arti.toList()
    )
}
