package com.daneevans.imt.di

import com.daneevans.imt.meshtastic.MeshtasticCommunicator
import com.daneevans.imt.meshtastic.MeshtasticServiceImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {

    @Binds
    @Singleton
    abstract fun bindMeshtasticCommunicator(
        impl: MeshtasticServiceImpl
    ): MeshtasticCommunicator
}
