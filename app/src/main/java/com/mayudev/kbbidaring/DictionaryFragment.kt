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

@AndroidEntryPoint
class DictionaryFragment : Fragment(R.layout.fragment_dictionary) {
    private var _binding: FragmentDictionaryBinding? = null
    private val binding get() = checkNotNull(_binding)
    private val viewModel: DictionaryViewModel by viewModels()
    private var suggestionDialog: AlertDialog? = null
    private var queryWatcher: TextWatcher? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentDictionaryBinding.bind(view)
        setupViews()
        setupListeners()

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.state.collect(::render) }
                launch { viewModel.events.collect(::handleEvent) }
            }
        }
    }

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

    private fun setupListeners() {
        queryWatcher = object : TextWatcher {
            override fun beforeTextChanged(text: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(text: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(text: Editable?) {
                if (text.isNullOrBlank() && viewModel.state.value !is DictionarySearchState.Idle) {
                    viewModel.clear()
                }
            }
        }.also(binding.editTextKosaKata::addTextChangedListener)

        binding.findButton.setOnClickListener {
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
            if (navController.currentDestination?.id == R.id.dictionaryFragment) {
                navController.navigate(
                    DictionaryFragmentDirections.actionDictionaryFragmentToArchiveFragment()
                )
            }
        }
    }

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

    private fun render(state: DictionarySearchState) {
        val isSuccess = state is DictionarySearchState.Success
        binding.progressCircular.isVisible = state is DictionarySearchState.Loading
        binding.resultFind.isVisible = isSuccess
        binding.addArchive.isVisible = isSuccess
        binding.deleteVocab.isVisible = isSuccess
        binding.resultNotFound.isVisible = state !is DictionarySearchState.Idle &&
            state !is DictionarySearchState.Loading && !isSuccess
        binding.initResult.isVisible = state is DictionarySearchState.Idle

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

    private fun handleEvent(event: DictionaryEvent) {
        val message = when (event) {
            is DictionaryEvent.Archived -> getString(R.string.archive_added, event.vocab)
            DictionaryEvent.ArchiveFailed -> getString(R.string.archive_save_failed)
        }
        Snackbar.make(binding.root, message, Snackbar.LENGTH_LONG).show()
    }

    override fun onStop() {
        suggestionDialog?.dismiss()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        _binding?.let { render(viewModel.state.value) }
    }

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
