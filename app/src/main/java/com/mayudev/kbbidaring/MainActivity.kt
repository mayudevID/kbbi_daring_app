package com.mayudev.kbbidaring

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.text.Editable
import android.text.TextWatcher
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.snackbar.Snackbar
import com.mayudev.kbbidaring.adapter.ListResultAdapter
import com.mayudev.kbbidaring.databinding.ActivityMainBinding
import com.mayudev.kbbidaring.dictionary.ArchivePersistence
import com.mayudev.kbbidaring.dictionary.DictionaryRepository
import com.mayudev.kbbidaring.dictionary.DictionarySearchController
import com.mayudev.kbbidaring.dictionary.DictionarySearchState
import com.mayudev.kbbidaring.dictionary.QueryValidationError
import com.mayudev.kbbidaring.retrofit.ApiService
import com.mayudev.kbbidaring.room.KosakataDB
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {
    private val activityJob: Job = SupervisorJob()
    private val activityScope = CoroutineScope(activityJob + Dispatchers.Main)
    private val archivePersistence by lazy {
        ArchivePersistence { record -> KosakataDB(applicationContext).kosakataDB().addKosakata(record) }
    }

    private lateinit var binding: ActivityMainBinding
    private lateinit var controller: DictionarySearchController
    private var suggestionDialog: AlertDialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        supportActionBar?.hide()
        setupViews()
        setupListeners()
        controller = DictionarySearchController(
            DictionaryRepository(ApiService.endpoint(applicationContext)),
            activityScope
        )
        activityScope.launch {
            controller.state.collect(::render)
        }
    }

    private fun setupViews() {
        binding.rvArti.setHasFixedSize(true)
        binding.rvArti.layoutManager = LinearLayoutManager(this)

        binding.progressCircular.isIndeterminate = true
        binding.progressCircular.isVisible = false
        binding.resultFind.isVisible = false
        binding.resultNotFound.isVisible = false
        binding.initResult.isVisible = true
        binding.addArchive.isVisible = false
        binding.deleteVocab.isVisible = false
    }

    private fun setupListeners() {
        val textData = binding.editTextKosaKata
        textData.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(text: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(text: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(text: Editable?) {
                if (text.isNullOrBlank() && ::controller.isInitialized &&
                    controller.state.value !is DictionarySearchState.Idle
                ) {
                    controller.clear()
                }
            }
        })
        binding.findButton.setOnClickListener {
            val keyboard = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            keyboard.hideSoftInputFromWindow(currentFocus?.windowToken, 0)
            controller.search(textData.text.toString())
        }

        binding.buttonInfo.setOnClickListener { showInfo() }
        binding.addArchive.setOnClickListener { view -> archiveCurrentResult(view) }
        binding.deleteVocab.setOnClickListener {
            suggestionDialog?.dismiss()
            controller.clear()
            textData.text.clear()
            binding.vocab.text = ""
            binding.lemma.text = ""
            binding.correctionText.text = ""
            binding.rvArti.adapter = null
        }
        binding.buttonArchive.setOnClickListener {
            startActivity(Intent(this, ListArchiveActivity::class.java))
        }
    }

    private fun showInfo() {
        val packageInfo = packageManager.getPackageInfo(packageName, 0)
        val versionCode = if (Build.VERSION.SDK_INT >= 28) {
            packageInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            packageInfo.versionCode.toLong()
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.info_title)
            .setMessage(getString(R.string.info_message, packageInfo.versionName.orEmpty(), versionCode))
            .setCancelable(false)
            .setPositiveButton(R.string.close, null)
            .show()
    }

    private fun archiveCurrentResult(anchor: View) {
        val result = (controller.state.value as? DictionarySearchState.Success)?.result ?: return
        val snapshot = archivePersistence.snapshot(result)
        activityScope.launch {
            try {
                withContext(Dispatchers.IO) { archivePersistence.save(snapshot) }
                Snackbar.make(
                    anchor,
                    getString(R.string.archive_added, snapshot.vocab),
                    Snackbar.LENGTH_SHORT
                ).show()
            } catch (_: Exception) {
                Snackbar.make(anchor, R.string.archive_save_failed, Snackbar.LENGTH_LONG).show()
            }
        }
    }

    private fun render(state: DictionarySearchState) {
        val isSuccess = state is DictionarySearchState.Success
        binding.progressCircular.isVisible = state is DictionarySearchState.Loading
        binding.resultFind.isVisible = isSuccess
        binding.addArchive.isVisible = isSuccess
        binding.deleteVocab.isVisible = isSuccess
        binding.resultNotFound.isVisible = state !is DictionarySearchState.Idle && state !is DictionarySearchState.Loading && !isSuccess
        binding.initResult.isVisible = state is DictionarySearchState.Idle

        if (state !is DictionarySearchState.Suggestions) suggestionDialog?.dismiss()

        when (state) {
            DictionarySearchState.Idle, is DictionarySearchState.Loading -> Unit
            is DictionarySearchState.Success -> showResult(state)
            is DictionarySearchState.Suggestions -> {
                binding.notFoundTextView.setText(R.string.suggestions_found)
                showSuggestions(state)
            }
            is DictionarySearchState.NotFound -> binding.notFoundTextView.setText(R.string.kosakata_tidak_ditemukan)
            is DictionarySearchState.ValidationError -> binding.notFoundTextView.setText(validationMessage(state.reason))
            is DictionarySearchState.NetworkError -> binding.notFoundTextView.setText(R.string.network_error)
            is DictionarySearchState.RateLimited -> binding.notFoundTextView.text = getString(
                R.string.rate_limited,
                state.retryAfterSeconds
            )
            is DictionarySearchState.ServerError -> binding.notFoundTextView.setText(R.string.server_error)
            is DictionarySearchState.InvalidResponse -> binding.notFoundTextView.setText(R.string.invalid_response)
            is DictionarySearchState.HttpError -> binding.notFoundTextView.setText(R.string.generic_network_error)
        }
    }

    private fun validationMessage(reason: QueryValidationError): Int = when (reason) {
        QueryValidationError.BLANK -> R.string.query_blank
        QueryValidationError.TOO_LONG -> R.string.query_too_long
        QueryValidationError.BAD_REQUEST -> R.string.query_invalid
    }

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

    private fun showSuggestions(state: DictionarySearchState.Suggestions) {
        if (isFinishing || isDestroyed || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) ||
            suggestionDialog?.isShowing == true
        ) return
        val labels = state.results.map { suggestion ->
            buildString {
                append(suggestion.headword)
                suggestion.note?.let { append(" — ").append(it) }
                suggestion.preview?.let {
                    append('\n').append(getString(R.string.suggestion_preview, it))
                }
            }
        }.toTypedArray()
        suggestionDialog = AlertDialog.Builder(this)
            .setTitle(R.string.choose_suggestion)
            .setItems(labels) { _, index ->
                state.results.getOrNull(index)?.let {
                    controller.selectSuggestion(state.originalQuery, it.slug)
                }
            }
            .setNegativeButton(R.string.close, null)
            .create()
            .also { it.show() }
    }

    override fun onResume() {
        super.onResume()
        if (::controller.isInitialized) render(controller.state.value)
    }

    override fun onStop() {
        suggestionDialog?.dismiss()
        super.onStop()
    }

    override fun onDestroy() {
        suggestionDialog?.dismiss()
        if (::controller.isInitialized) controller.close()
        activityScope.cancel()
        super.onDestroy()
    }
}
