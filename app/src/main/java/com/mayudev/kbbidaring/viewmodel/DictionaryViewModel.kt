package com.mayudev.kbbidaring.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mayudev.kbbidaring.archive.ArchiveRepository
import com.mayudev.kbbidaring.dictionary.DictionaryInput
import com.mayudev.kbbidaring.dictionary.DictionaryRepository
import com.mayudev.kbbidaring.dictionary.DictionarySearchState
import com.mayudev.kbbidaring.dictionary.InputValidation
import com.mayudev.kbbidaring.dictionary.SearchInput
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Pemilik state pencarian kamus serta koordinasi penyimpanan hasil ke arsip.
 *
 * Repository diterima melalui constructor injection dari Hilt. State yang
 * dapat dirender dipublikasikan lewat StateFlow read-only, sedangkan notifikasi
 * sementara dikirim lewat Channel buffered. `viewModelScope` membatasi kerja
 * jaringan dan database pada umur ViewModel. Sinkronisasi, pembatalan Job, dan
 * nomor generasi bersama-sama mencegah hasil permintaan lama mengganti state
 * terbaru; pembatalan tetap kooperatif dan tidak membatalkan proses secara paksa.
 *
 * @property repository Repository untuk lookup kata dan saran API.
 * @property archiveRepository Abstraksi penyimpanan snapshot ke Room.
 */
@HiltViewModel
class DictionaryViewModel @Inject constructor(
    private val repository: DictionaryRepository,
    private val archiveRepository: ArchiveRepository
) : ViewModel() {
    /** State tulis internal untuk mengirim transisi pencarian ke UI. */
    private val mutableState = MutableStateFlow<DictionarySearchState>(DictionarySearchState.Idle)
    /** Tampilan read-only dari state yang diamati [DictionaryFragment]. */
    val state: StateFlow<DictionarySearchState> = mutableState.asStateFlow()

    /** Buffer event singkat agar producer tidak langsung bergantung pada kolektor UI. */
    private val eventChannel = Channel<DictionaryEvent>(Channel.BUFFERED)
    /** Tampilan Flow untuk mengoleksi event selama lifecycle UI aktif. */
    val events = eventChannel.receiveAsFlow()

    /** Nomor identitas permintaan; perubahan nilai membatalkan otoritas hasil lama. */
    private var generation = 0L
    /** Job lookup yang terakhir dijalankan dan mungkin masih aktif. */
    private var currentJob: Job? = null
    /** Kunci permintaan aktif untuk mencegah duplikasi yang sedang berlangsung. */
    private var activeKey: String? = null
    /** Kunci terakhir untuk menahan lookup duplikat setelah hasil tertentu selesai. */
    private var lastKey: String? = null

    /**
     * Memvalidasi query, menolak permintaan duplikat, atau memulai lookup baru.
     * Dipanggil Fragment saat pengguna menekan tombol cari. Blok tersinkronisasi
     * agar perubahan Job, kunci, generasi, dan state tetap konsisten.
     *
     * @param rawInput Teks mentah dari kolom pencarian.
     */
    @Synchronized
    fun search(rawInput: String) {
        when (val validation = DictionaryInput.validate(rawInput)) {
            is InputValidation.Invalid -> {
                invalidate()
                mutableState.value = DictionarySearchState.ValidationError(validation.reason)
            }
            is InputValidation.Valid -> {
                val input = validation.input
                val key = "query:${input.normalizedQuery}"
                // Permintaan identik yang masih berjalan tidak perlu menggandakan HTTP call.
                if (currentJob?.isActive == true && activeKey == key) return
                // Hasil tertentu dapat dipakai kembali sampai query berubah atau di-reset.
                if (lastKey == key && isCompletedResult(mutableState.value)) return
                launchSearch(input, key) { repository.search(input) }
            }
        }
    }

    /**
     * Memvalidasi ulang query asal dan menjalankan lookup menggunakan slug saran.
     * Validasi diulang di batas ViewModel karena argumen dapat berasal dari
     * event UI dan repository juga memeriksa slug sebelum membentuk path API.
     *
     * @param originalQuery Query yang awalnya dimasukkan pengguna.
     * @param slug Slug yang dipilih dari daftar saran API.
     */
    @Synchronized
    fun selectSuggestion(originalQuery: String, slug: String) {
        val input = when (val validation = DictionaryInput.validate(originalQuery)) {
            is InputValidation.Valid -> validation.input
            is InputValidation.Invalid -> {
                invalidate()
                mutableState.value = DictionarySearchState.ValidationError(validation.reason)
                return
            }
        }
        val key = "suggestion:${input.normalizedQuery}:${slug.trim()}"
        if (currentJob?.isActive == true && activeKey == key) return
        launchSearch(input, key) { repository.lookupSuggestion(input, slug) }
    }

    /** Membatalkan pencarian aktif, menghapus kunci duplikasi, dan kembali ke Idle. */
    @Synchronized
    fun clear() {
        invalidate()
        mutableState.value = DictionarySearchState.Idle
    }

    /**
     * Menyimpan hasil sukses yang sedang ditampilkan sebagai snapshot arsip.
     * Bila state bukan Success fungsi langsung selesai. Event konfirmasi dikirim
     * setelah operasi repository berhasil; kegagalan biasa menjadi event gagal,
     * sedangkan [CancellationException] diteruskan agar lifecycle dapat membatalkan kerja.
     */
    fun saveCurrentResult() {
        val result = (mutableState.value as? DictionarySearchState.Success)?.result ?: return
        viewModelScope.launch {
            try {
                archiveRepository.save(result)
                eventChannel.send(DictionaryEvent.Archived(result.originalQuery))
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                eventChannel.send(DictionaryEvent.ArchiveFailed)
            }
        }
    }

    /**
     * Membatalkan job lama, menginisialisasi state Loading, lalu menjalankan
     * permintaan baru pada `viewModelScope`. Hasil hanya diterapkan jika nomor
     * generasinya masih yang terbaru; ini menutup celah respons terlambat yang
     * tiba setelah pembatalan jaringan.
     *
     * @param input Query tervalidasi untuk state dan pemetaan hasil.
     * @param key Identitas lookup untuk deduplikasi.
     * @param request Operasi suspend yang mengembalikan state repository.
     */
    private fun launchSearch(
        input: SearchInput,
        key: String,
        request: suspend () -> DictionarySearchState
    ) {
        generation += 1
        val requestGeneration = generation
        // Batalkan job sebelumnya, lalu gunakan generasi baru sebagai pagar hasil usang.
        currentJob?.cancel()
        activeKey = key
        lastKey = key
        mutableState.value = DictionarySearchState.Loading(input.originalQuery)
        currentJob = viewModelScope.launch {
            val result = try {
                request()
            } catch (cancellation: CancellationException) {
                return@launch
            } catch (_: Exception) {
                DictionarySearchState.InvalidResponse(input.originalQuery)
            }
            synchronized(this@DictionaryViewModel) {
                // Callback lama dapat tetap selesai; hanya generasi terbaru boleh menulis state.
                if (requestGeneration == generation) {
                    mutableState.value = result
                    currentJob = null
                    activeKey = null
                }
            }
        }
    }

    /** Menentukan state hasil mana yang dianggap selesai untuk deduplikasi query. */
    private fun isCompletedResult(state: DictionarySearchState): Boolean =
        state is DictionarySearchState.Success ||
            state is DictionarySearchState.Suggestions ||
            state is DictionarySearchState.NotFound

    /**
     * Membuat hasil aktif kehilangan hak untuk mengubah state lalu membatalkan
     * Job yang masih ada. Kenaikan generasi juga melindungi dari callback yang
     * selesai setelah pembatalan diminta.
     */
    private fun invalidate() {
        generation += 1
        currentJob?.cancel()
        currentJob = null
        activeKey = null
        lastKey = null
    }
}

/** Event sementara yang dikirim DictionaryViewModel kepada layar pencarian. */
sealed class DictionaryEvent {
    /** Berarti arsip berhasil ditulis; [vocab] adalah query yang tersimpan. */
    data class Archived(val vocab: String) : DictionaryEvent()
    /** Berarti penyimpanan arsip gagal; tidak membawa detail exception ke UI. */
    object ArchiveFailed : DictionaryEvent()
}
