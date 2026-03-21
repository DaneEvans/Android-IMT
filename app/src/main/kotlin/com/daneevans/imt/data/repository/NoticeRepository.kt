package com.daneevans.imt.data.repository

import com.daneevans.imt.data.local.NoticeDao
import com.daneevans.imt.data.local.NoticeEntity
import com.daneevans.imt.data.model.Notice
import com.daneevans.imt.meshtastic.MeshtasticCommunicator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NoticeRepository @Inject constructor(
    private val noticeDao: NoticeDao,
    private val meshtasticCommunicator: MeshtasticCommunicator
) {
    fun getAllNotices(): Flow<List<Notice>> =
        noticeDao.getAllNotices().map { entities -> entities.map { it.toDomain() } }

    suspend fun addNotice(notice: Notice) {
        noticeDao.insertNotice(NoticeEntity.fromDomain(notice))
        meshtasticCommunicator.sendNotice(notice)
    }

    suspend fun removeNotice(noticeId: String) {
        noticeDao.deleteNoticeById(noticeId)
    }

    suspend fun receiveNotice(notice: Notice) {
        noticeDao.insertNotice(NoticeEntity.fromDomain(notice))
    }
}
