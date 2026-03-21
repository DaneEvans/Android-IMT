package com.daneevans.imt.di

import android.content.Context
import androidx.room.Room
import com.daneevans.imt.data.local.IMTDatabase
import com.daneevans.imt.data.local.NoticeDao
import com.daneevans.imt.data.local.PersonDao
import com.daneevans.imt.data.local.StatusDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideIMTDatabase(@ApplicationContext context: Context): IMTDatabase =
        Room.databaseBuilder(context, IMTDatabase::class.java, "imt_database")
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideNoticeDao(db: IMTDatabase): NoticeDao = db.noticeDao()

    @Provides
    fun providePersonDao(db: IMTDatabase): PersonDao = db.personDao()

    @Provides
    fun provideStatusDao(db: IMTDatabase): StatusDao = db.statusDao()
}
