package goneepic.imt.domain.usecase

import goneepic.imt.data.repository.StatusRepository
import javax.inject.Inject

class RemovePersonUseCase @Inject constructor(
    private val repository: StatusRepository
) {
    suspend operator fun invoke(personId: String) {
        repository.removePerson(personId)
    }
}


