package com.daneevans.imt.domain.usecase

import com.daneevans.imt.data.repository.StatusRepository
import javax.inject.Inject

class RemoveStatusUseCase @Inject constructor(
    private val repository: StatusRepository
) {
    suspend operator fun invoke(statusId: String) {
        repository.removeStatus(statusId)
    }
}
