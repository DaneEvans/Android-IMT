package com.daneevans.imt.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.daneevans.imt.data.model.Notice

@Entity(tableName = "notices")
data class NoticeEntity(
    @PrimaryKey val id: String,
    val title: String,
    val body: String,
    val author: String,
    val timestamp: Long
) {
    fun toDomain() = Notice(id, title, body, author, timestamp)

    companion object {
        fun fromDomain(notice: Notice) = NoticeEntity(
            id = notice.id,
            title = notice.title,
            body = notice.body,
            author = notice.author,
            timestamp = notice.timestamp
        )
    }
}
