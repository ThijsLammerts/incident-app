package incident.android

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import incident.android.di.dataModule
import incident.android.di.networkModule
import incident.android.di.viewModelModule
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

// ImageLoaderFactory: every AsyncImage uses the ImageLoader from Koin, which adds the access token
class MainApplication : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()

        startKoin {
            androidContext(this@MainApplication)
            modules(networkModule, dataModule, viewModelModule)
        }
    }

    override fun newImageLoader(): ImageLoader = get()
}
