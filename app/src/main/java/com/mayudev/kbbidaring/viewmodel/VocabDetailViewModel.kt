package com.mayudev.kbbidaring.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.asLiveData
import com.mayudev.kbbidaring.archive.ArchiveRepository
import com.mayudev.kbbidaring.room.Kosakata
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import javax.inject.Inject

/**
 * Mengamati record arsip yang dipilih berdasarkan ID database.
 *
 * [ArchiveRepository] disuntikkan melalui constructor. ID nullable dimulai
 * dengan `null`; [filterNotNull] menunggu pemilihan record, sedangkan
 * [flatMapLatest] menghentikan koleksi ID sebelumnya saat ID baru dipilih.
 * Hasil Flow dipaparkan sebagai LiveData agar Fragment dapat mengamati dengan
 * LifecycleOwner. State ViewModel dapat bertahan saat perubahan konfigurasi,
 * tetapi tidak menyimpan salinan isi record dan tidak menjamin pemulihan setelah
 * proses Android dihentikan.
 *
 * @property selectedRecordId ID record yang terakhir diminta.
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class VocabDetailViewModel @Inject constructor(
    repository: ArchiveRepository
) : ViewModel() {
    /** ID pilihan sebelum ada argumen; null mencegah query tanpa record terpilih. */
    private val selectedRecordId = MutableStateFlow<Int?>(null)
    /** Hasil query aktif; null dari Room berarti record tidak tersedia. */
    val record: LiveData<Kosakata?> = selectedRecordId
        .filterNotNull()
        .flatMapLatest(repository::observeRecord)
        .asLiveData()

    /** Mengganti ID yang diamati sehingga query repository beralih ke record tersebut. */
    fun loadRecord(id: Int) {
        selectedRecordId.value = id
    }
}
