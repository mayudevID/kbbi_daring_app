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

@HiltViewModel
class KosakataViewModel @Inject constructor(
    private val repository: ArchiveRepository
) : ViewModel() {
    val allKosakata: LiveData<List<Kosakata>> = repository.observeAll()

    private val eventChannel = Channel<ArchiveEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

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

sealed class ArchiveEvent {
    data class Deleted(val vocab: String) : ArchiveEvent()
    object DeleteFailed : ArchiveEvent()
}
