package goneepic.imt

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import goneepic.imt.di.ImtKoinApp
import org.koin.android.ext.koin.androidContext
import org.koin.plugin.module.dsl.startKoin

@HiltAndroidApp
class IMTApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin<ImtKoinApp> { androidContext(this@IMTApplication) }
    }
}
