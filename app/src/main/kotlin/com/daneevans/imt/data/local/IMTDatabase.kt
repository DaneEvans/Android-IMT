package com.daneevans.imt.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [NoticeEntity::class, PersonEntity::class, StatusEntity::class],
    version = 1,
    exportSchema = false
)
abstract class IMTDatabase : RoomDatabase() {
    abstract fun noticeDao(): NoticeDao
    abstract fun personDao(): PersonDao
    abstract fun statusDao(): StatusDao
}
