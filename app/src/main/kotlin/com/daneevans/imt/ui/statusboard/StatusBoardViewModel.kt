package com.daneevans.imt.ui.statusboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.daneevans.imt.data.model.Person
import com.daneevans.imt.data.model.Status
import com.daneevans.imt.data.repository.StatusRepository
import com.daneevans.imt.domain.usecase.AddPersonUseCase
import com.daneevans.imt.domain.usecase.AddStatusUseCase
import com.daneevans.imt.domain.usecase.RemovePersonUseCase
import com.daneevans.imt.domain.usecase.RemoveStatusUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class StatusBoardViewModel @Inject constructor(
    private val statusRepository: StatusRepository,
    private val addPersonUseCase: AddPersonUseCase,
    private val removePersonUseCase: RemovePersonUseCase,
    private val addStatusUseCase: AddStatusUseCase,
    private val removeStatusUseCase: RemoveStatusUseCase
) : ViewModel() {

    val persons: StateFlow<List<Person>> = statusRepository.getAllPersons()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val statuses: StateFlow<List<Status>> = statusRepository.getAllStatuses()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addPerson(name: String) {
        viewModelScope.launch { addPersonUseCase(name) }
    }

    fun removePerson(personId: String) {
        viewModelScope.launch { removePersonUseCase(personId) }
    }

    fun updatePersonStatus(person: Person, status: Status) {
        viewModelScope.launch { statusRepository.updatePersonStatus(person, status) }
    }

    fun addStatus(name: String, colorHex: String = "#607D8B") {
        viewModelScope.launch { addStatusUseCase(name, colorHex) }
    }

    fun removeStatus(statusId: String) {
        viewModelScope.launch { removeStatusUseCase(statusId) }
    }
}
