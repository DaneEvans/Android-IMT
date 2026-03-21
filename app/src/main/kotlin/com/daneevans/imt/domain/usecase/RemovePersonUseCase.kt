package com.daneevans.imt.domain.usecase

import com.daneevans.imt.data.repository.StatusRepository
import javax.inject.Inject

class RemovePersonUseCase @Inject constructor(
    private val repository: StatusRepository
) {
    suspend operator fun invoke(personId: String) {
        repository.removePerson(personId)
    }
}
