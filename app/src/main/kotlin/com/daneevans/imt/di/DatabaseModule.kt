package goneepic.imt.di

import android.content.Context
import androidx.room.Room
import goneepic.imt.data.local.IMTDatabase
import goneepic.imt.data.local.NoticeDao
import goneepic.imt.data.local.PersonDao
import goneepic.imt.data.local.StatusDao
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


