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

@HiltViewModel
class DictionaryViewModel @Inject constructor(
    private val repository: DictionaryRepository,
    private val archiveRepository: ArchiveRepository
) : ViewModel() {
    private val mutableState = MutableStateFlow<DictionarySearchState>(DictionarySearchState.Idle)
    val state: StateFlow<DictionarySearchState> = mutableState.asStateFlow()

    private val eventChannel = Channel<DictionaryEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    private var generation = 0L
    private var currentJob: Job? = null
    private var activeKey: String? = null
    private var lastKey: String? = null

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
                if (currentJob?.isActive == true && activeKey == key) return
                if (lastKey == key && isCompletedResult(mutableState.value)) return
                launchSearch(input, key) { repository.search(input) }
            }
        }
    }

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

    @Synchronized
    fun clear() {
        invalidate()
        mutableState.value = DictionarySearchState.Idle
    }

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

    private fun launchSearch(
        input: SearchInput,
        key: String,
        request: suspend () -> DictionarySearchState
    ) {
        generation += 1
        val requestGeneration = generation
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
                if (requestGeneration == generation) {
                    mutableState.value = result
                    currentJob = null
                    activeKey = null
                }
            }
        }
    }

    private fun isCompletedResult(state: DictionarySearchState): Boolean =
        state is DictionarySearchState.Success ||
            state is DictionarySearchState.Suggestions ||
            state is DictionarySearchState.NotFound

    private fun invalidate() {
        generation += 1
        currentJob?.cancel()
        currentJob = null
        activeKey = null
        lastKey = null
    }
}

sealed class DictionaryEvent {
    data class Archived(val vocab: String) : DictionaryEvent()
    object ArchiveFailed : DictionaryEvent()
}
