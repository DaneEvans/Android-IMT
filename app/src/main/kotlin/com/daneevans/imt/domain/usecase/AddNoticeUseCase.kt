package com.daneevans.imt.domain.usecase

import com.daneevans.imt.data.model.Notice
import com.daneevans.imt.data.repository.NoticeRepository
import java.util.UUID
import javax.inject.Inject

class AddNoticeUseCase @Inject constructor(
    private val repository: NoticeRepository
) {
    suspend operator fun invoke(title: String, body: String, author: String) {
        val notice = Notice(
            id = UUID.randomUUID().toString(),
            title = title,
            body = body,
            author = author,
            timestamp = System.currentTimeMillis()
        )
        repository.addNotice(notice)
    }
}
