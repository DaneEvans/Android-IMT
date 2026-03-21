package goneepic.imt.domain.usecase

import goneepic.imt.data.repository.NoticeRepository
import javax.inject.Inject

class RemoveNoticeUseCase @Inject constructor(
    private val repository: NoticeRepository
) {
    suspend operator fun invoke(noticeId: String) {
        repository.removeNotice(noticeId)
    }
}


