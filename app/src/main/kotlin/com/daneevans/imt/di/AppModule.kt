package goneepic.imt.di

import goneepic.imt.meshtastic.CoreMeshtasticCommunicator
import goneepic.imt.meshtastic.MeshtasticCommunicator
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
        impl: CoreMeshtasticCommunicator
    ): MeshtasticCommunicator
}
