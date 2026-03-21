package com.daneevans.imt.domain.usecase

import com.daneevans.imt.data.model.Status
import com.daneevans.imt.data.repository.StatusRepository
import java.util.UUID
import javax.inject.Inject

class AddStatusUseCase @Inject constructor(
    private val repository: StatusRepository
) {
    suspend operator fun invoke(name: String, colorHex: String = "#607D8B") {
        val status = Status(
            id = UUID.randomUUID().toString(),
            name = name,
            colorHex = colorHex
        )
        repository.addStatus(status)
    }
}
