package goneepic.imt.domain.usecase

import goneepic.imt.data.model.Person
import goneepic.imt.data.repository.StatusRepository
import java.util.UUID
import javax.inject.Inject

class AddPersonUseCase @Inject constructor(
    private val repository: StatusRepository
) {
    suspend operator fun invoke(name: String) {
        val person = Person(
            id = UUID.randomUUID().toString(),
            name = name,
            statusId = null,
            lastUpdated = System.currentTimeMillis()
        )
        repository.addPerson(person)
    }
}


