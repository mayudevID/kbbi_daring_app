package com.mayudev.kbbidaring.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mayudev.kbbidaring.archive.ArchiveRepository
import com.mayudev.kbbidaring.room.Kosakata
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Menyediakan arsip sebagai LiveData repository dan menangani perintah hapus.
 *
 * Daftar tidak disalin ke state observasi kedua: ViewModel mengekspos LiveData
 * repository secara langsung. Mutasi berjalan pada `viewModelScope`, dan event
 * hasil hanya dikirim setelah repository menyelesaikan operasi suspend.
 * [CancellationException] diteruskan untuk menghormati pembatalan lifecycle.
 *
 * @property repository Abstraksi untuk mengamati dan menghapus record arsip.
 */
@HiltViewModel
class KosakataViewModel @Inject constructor(
    private val repository: ArchiveRepository
) : ViewModel() {
    /** Sumber daftar arsip yang diteruskan langsung tanpa state duplikat. */
    val allKosakata: LiveData<List<Kosakata>> = repository.observeAll()

    /** Kanal event hasil hapus yang bersifat sementara. */
    private val eventChannel = Channel<ArchiveEvent>(Channel.BUFFERED)
    /** Flow event untuk dikoleksi oleh Fragment saat lifecycle view aktif. */
    val events = eventChannel.receiveAsFlow()

    /** Menghapus record secara asinkron dan mengirim event sukses atau gagal. */
    fun deleteData(data: Kosakata) {
        viewModelScope.launch {
            try {
                repository.delete(data)
                eventChannel.send(ArchiveEvent.Deleted(data.vocab))
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                eventChannel.send(ArchiveEvent.DeleteFailed)
            }
        }
    }
}

/** Event sementara hasil operasi penghapusan arsip. */
sealed class ArchiveEvent {
    /** Penghapusan berhasil; [vocab] dipakai untuk pesan Snackbar. */
    data class Deleted(val vocab: String) : ArchiveEvent()
    /** Penghapusan gagal; UI menampilkan pesan generik. */
    object DeleteFailed : ArchiveEvent()
}
