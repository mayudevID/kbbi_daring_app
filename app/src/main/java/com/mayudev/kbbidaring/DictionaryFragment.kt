package com.mayudev.kbbidaring

import android.app.AlertDialog
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.snackbar.Snackbar
import com.mayudev.kbbidaring.adapter.ListResultAdapter
import com.mayudev.kbbidaring.databinding.FragmentDictionaryBinding
import com.mayudev.kbbidaring.dictionary.DictionarySearchState
import com.mayudev.kbbidaring.dictionary.QueryValidationError
import com.mayudev.kbbidaring.viewmodel.DictionaryEvent
import com.mayudev.kbbidaring.viewmodel.DictionaryViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/**
 * Layar pencarian yang menerjemahkan interaksi pengguna menjadi pemanggilan
 * [DictionaryViewModel] dan menampilkan state serta event hasilnya.
 *
 * Fragment mengamati StateFlow dan Channel hanya ketika view berada pada
 * Lifecycle `STARTED`. ViewBinding dan adapter dimiliki selama Fragment View
 * Lifecycle, sedangkan ViewModel dapat bertahan melewati pembuatan ulang view.
 * Hilt menyediakan ViewModel melalui integrasi AndroidX.
 */
@AndroidEntryPoint
class DictionaryFragment : Fragment(R.layout.fragment_dictionary) {
    /** Referensi nullable yang hanya terisi selama view Fragment masih ada. */
    private var _binding: FragmentDictionaryBinding? = null
    /** Akses non-null ke binding; valid setelah [onViewCreated] hingga [onDestroyView]. */
    private val binding get() = checkNotNull(_binding)
    /** ViewModel yang mempertahankan state pencarian selama konfigurasi view berubah. */
    private val viewModel: DictionaryViewModel by viewModels()
    /** Dialog saran aktif agar dapat ditutup saat lifecycle view berhenti. */
    private var suggestionDialog: AlertDialog? = null
    /** TextWatcher yang disimpan agar dapat dilepas dari EditText saat view dihancurkan. */
    private var queryWatcher: TextWatcher? = null

    /**
     * Mengikat layout, menyiapkan komponen dan listener, lalu memulai kolektor
     * state serta event dengan scope milik lifecycle view.
     *
     * @param view View yang baru dibuat dari layout Fragment.
     * @param savedInstanceState state framework sebelumnya, bila tersedia.
     */
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentDictionaryBinding.bind(view)
        setupViews()
        setupListeners()

        // Scope berhenti bersama view; repeatOnLifecycle memasang ulang kolektor
        // saat layar kembali ke STARTED setelah berada di STOPPED.
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.state.collect(::render) }
                launch { viewModel.events.collect(::handleEvent) }
            }
        }
    }

    /** Menyiapkan RecyclerView dan menetapkan tampilan awal untuk state Idle. */
    private fun setupViews() {
        binding.rvArti.setHasFixedSize(true)
        binding.rvArti.layoutManager = LinearLayoutManager(requireContext())
        binding.progressCircular.isIndeterminate = true
        binding.progressCircular.isVisible = false
        binding.resultFind.isVisible = false
        binding.resultNotFound.isVisible = false
        binding.initResult.isVisible = true
        binding.addArchive.isVisible = false
        binding.deleteVocab.isVisible = false
    }

    /**
     * Menghubungkan input, tombol, keyboard, dan navigasi dengan aksi UI.
     * TextWatcher hanya merespons penghapusan input menjadi kosong; validasi
     * dan pencarian tetap menjadi tanggung jawab ViewModel dan domain.
     */
    private fun setupListeners() {
        queryWatcher = object : TextWatcher {
            /** Tidak melakukan kerja sebelum teks berubah karena tidak ada state yang perlu disimpan. */
            override fun beforeTextChanged(text: CharSequence?, start: Int, count: Int, after: Int) = Unit
            /** Tidak melakukan kerja ketika perubahan teks sedang berlangsung. */
            override fun onTextChanged(text: CharSequence?, start: Int, before: Int, count: Int) = Unit
            /** Mengembalikan hasil ke state Idle saat pengguna mengosongkan query. */
            override fun afterTextChanged(text: Editable?) {
                if (text.isNullOrBlank() && viewModel.state.value !is DictionarySearchState.Idle) {
                    viewModel.clear()
                }
            }
        }.also(binding.editTextKosaKata::addTextChangedListener)

        binding.findButton.setOnClickListener {
            // Sembunyikan keyboard sebelum permintaan dimulai dan hasil dirender.
            val keyboard = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            keyboard.hideSoftInputFromWindow(binding.editTextKosaKata.windowToken, 0)
            viewModel.search(binding.editTextKosaKata.text.toString())
        }
        binding.buttonInfo.setOnClickListener { showInfo() }
        binding.addArchive.setOnClickListener { viewModel.saveCurrentResult() }
        binding.deleteVocab.setOnClickListener {
            suggestionDialog?.dismiss()
            viewModel.clear()
            binding.editTextKosaKata.text.clear()
            binding.vocab.text = ""
            binding.lemma.text = ""
            binding.correctionText.text = ""
            binding.rvArti.adapter = null
        }
        binding.buttonArchive.setOnClickListener {
            val navController = findNavController()
            // Pemeriksaan destination mencegah tap berulang menumpuk layar arsip.
            if (navController.currentDestination?.id == R.id.dictionaryFragment) {
                navController.navigate(
                    DictionaryFragmentDirections.actionDictionaryFragmentToArchiveFragment()
                )
            }
        }
    }

    /** Menampilkan versi aplikasi pada dialog informasi menggunakan API sesuai level Android. */
    private fun showInfo() {
        val packageInfo = requireContext().packageManager.getPackageInfo(requireContext().packageName, 0)
        val versionCode = if (Build.VERSION.SDK_INT >= 28) {
            packageInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            packageInfo.versionCode.toLong()
        }
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.info_title)
            .setMessage(getString(R.string.info_message, packageInfo.versionName.orEmpty(), versionCode))
            .setCancelable(false)
            .setPositiveButton(R.string.close, null)
            .show()
    }

    /**
     * Merender setiap varian [DictionarySearchState] ke indikator, pesan,
     * dialog saran, atau daftar definisi. Dipanggil oleh kolektor state dan
     * [onResume] untuk menyelaraskan tampilan setelah layar kembali aktif.
     *
     * @param state State terbaru milik ViewModel.
     */
    private fun render(state: DictionarySearchState) {
        val isSuccess = state is DictionarySearchState.Success
        binding.progressCircular.isVisible = state is DictionarySearchState.Loading
        binding.resultFind.isVisible = isSuccess
        binding.addArchive.isVisible = isSuccess
        binding.deleteVocab.isVisible = isSuccess
        binding.resultNotFound.isVisible = state !is DictionarySearchState.Idle &&
            state !is DictionarySearchState.Loading && !isSuccess
        binding.initResult.isVisible = state is DictionarySearchState.Idle

        // Jangan biarkan dialog lama menutupi hasil state yang sudah berubah.
        if (state !is DictionarySearchState.Suggestions) suggestionDialog?.dismiss()

        when (state) {
            DictionarySearchState.Idle, is DictionarySearchState.Loading -> Unit
            is DictionarySearchState.Success -> showResult(state)
            is DictionarySearchState.Suggestions -> {
                binding.notFoundTextView.setText(R.string.suggestions_found)
                showSuggestions(state)
            }
            is DictionarySearchState.NotFound ->
                binding.notFoundTextView.setText(R.string.kosakata_tidak_ditemukan)
            is DictionarySearchState.ValidationError ->
                binding.notFoundTextView.setText(validationMessage(state.reason))
            is DictionarySearchState.NetworkError -> binding.notFoundTextView.setText(R.string.network_error)
            is DictionarySearchState.RateLimited -> binding.notFoundTextView.text =
                getString(R.string.rate_limited, state.retryAfterSeconds)
            is DictionarySearchState.ServerError -> binding.notFoundTextView.setText(R.string.server_error)
            is DictionarySearchState.InvalidResponse -> binding.notFoundTextView.setText(R.string.invalid_response)
            is DictionarySearchState.HttpError -> binding.notFoundTextView.setText(R.string.generic_network_error)
        }
    }

    /** Memilih resource pesan validasi yang sesuai dengan penyebab input ditolak. */
    private fun validationMessage(reason: QueryValidationError): Int = when (reason) {
        QueryValidationError.BLANK -> R.string.query_blank
        QueryValidationError.TOO_LONG -> R.string.query_too_long
        QueryValidationError.BAD_REQUEST -> R.string.query_invalid
    }

    /**
     * Menampilkan lema, koreksi yang dikenali, dan definisi yang sudah dipetakan.
     * Adapter baru dibuat dari snapshot daftar definisi milik hasil sukses.
     *
     * @param state Hasil sukses yang akan ditampilkan.
     */
    private fun showResult(state: DictionarySearchState.Success) {
        val result = state.result
        binding.vocab.text = result.originalQuery
        binding.lemma.text = result.lema
        result.correction?.let { correction ->
            val kind = when (correction.type) {
                "nonstandard" -> getString(R.string.correction_nonstandard)
                "typo" -> getString(R.string.correction_typo)
                "derived" -> getString(R.string.correction_derived)
                else -> null
            }
            if (kind == null) {
                binding.correctionText.isVisible = false
            } else {
                binding.correctionText.text = getString(
                    R.string.correction_message,
                    correction.input,
                    kind,
                    correction.canonical
                )
                binding.correctionText.isVisible = true
            }
        } ?: run {
            binding.correctionText.text = ""
            binding.correctionText.isVisible = false
        }
        binding.rvArti.adapter = ListResultAdapter(ArrayList(result.arti))
    }

    /**
     * Memunculkan pilihan saran hanya ketika Fragment sudah resumed dan belum
     * ada dialog lain. Pilihan meneruskan slug API ke ViewModel untuk lookup.
     *
     * @param state State berisi query asli dan daftar saran.
     */
    private fun showSuggestions(state: DictionarySearchState.Suggestions) {
        // Hindari membuat dialog di luar lifecycle interaktif atau dialog duplikat.
        if (!isResumed || suggestionDialog?.isShowing == true) return
        val labels = state.results.map { suggestion ->
            buildString {
                append(suggestion.headword)
                suggestion.note?.let { append(" — ").append(it) }
                suggestion.preview?.let { append('\n').append(getString(R.string.suggestion_preview, it)) }
            }
        }.toTypedArray()
        suggestionDialog = AlertDialog.Builder(requireContext())
            .setTitle(R.string.choose_suggestion)
            .setItems(labels) { _, index ->
                state.results.getOrNull(index)?.let {
                    viewModel.selectSuggestion(state.originalQuery, it.slug)
                }
            }
            .setNegativeButton(R.string.close, null)
            .create()
            .also { it.show() }
    }

    /** Mengubah event arsip sekali lewat menjadi umpan balik Snackbar. */
    private fun handleEvent(event: DictionaryEvent) {
        val message = when (event) {
            is DictionaryEvent.Archived -> getString(R.string.archive_added, event.vocab)
            DictionaryEvent.ArchiveFailed -> getString(R.string.archive_save_failed)
        }
        Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).show()
    }

    /** Menutup dialog yang memakai konteks view saat Activity tidak lagi terlihat. */
    override fun onStop() {
        suggestionDialog?.dismiss()
        super.onStop()
    }

    /** Menyelaraskan ulang widget dari state yang tetap dimiliki ViewModel. */
    override fun onResume() {
        super.onResume()
        _binding?.let { render(viewModel.state.value) }
    }

    /**
     * Melepas dialog, TextWatcher, adapter, dan binding agar view lama tidak
     * tertahan setelah Fragment mempertahankan instance dirinya.
     */
    override fun onDestroyView() {
        suggestionDialog?.dismiss()
        suggestionDialog = null
        queryWatcher?.let(binding.editTextKosaKata::removeTextChangedListener)
        queryWatcher = null
        binding.rvArti.adapter = null
        _binding = null
        super.onDestroyView()
    }
}
