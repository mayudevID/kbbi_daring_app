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

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class VocabDetailViewModel @Inject constructor(
    repository: ArchiveRepository
) : ViewModel() {
    private val selectedRecordId = MutableStateFlow<Int?>(null)
    val record: LiveData<Kosakata?> = selectedRecordId
        .filterNotNull()
        .flatMapLatest(repository::observeRecord)
        .asLiveData()

    fun loadRecord(id: Int) {
        selectedRecordId.value = id
    }
}
