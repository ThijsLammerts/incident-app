package incident.android.di

import incident.android.R
import coil.ImageLoader
import incident.android.data.api.AuthApi
import incident.android.data.api.AuthImageInterceptor
import incident.android.data.api.SessionManager
import incident.android.data.api.ServerConfig
import incident.android.data.api.IncidentApi
import incident.android.data.api.UserApi
import incident.android.data.api.VehicleApi
import incident.android.data.repository.AuthRepository
import incident.android.data.repository.DefaultAuthRepository
import incident.android.data.repository.DefaultIncidentRepository
import incident.android.data.repository.DefaultUserRepository
import incident.android.data.repository.DefaultVehicleRepository
import incident.android.data.repository.IncidentRepository
import incident.android.data.repository.UserRepository
import incident.android.data.repository.VehicleRepository
import incident.android.data.store.IncidentDataStore
import incident.android.data.store.TokenPreferences
import incident.android.data.store.TokenStore
import incident.android.util.IncidentDisplayHelper
import incident.android.viewmodel.IncidentDetailViewModel
import incident.android.viewmodel.IncidentManagementViewModel
import incident.android.viewmodel.LoginViewModel
import incident.android.viewmodel.MyIncidentDetailViewModel
import incident.android.viewmodel.MyIncidentListViewModel
import incident.android.viewmodel.RegisterViewModel
import incident.android.viewmodel.ReportIncidentViewModel
import incident.android.viewmodel.UserManagementViewModel
import incident.android.viewmodel.UserViewModel
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.core.scope.Scope
import org.koin.dsl.module

val networkModule = module {
    // the backend address, configured in res/values/config.xml
    single { ServerConfig(androidContext().getString(R.string.server_url)) }
    single {
        HttpClient(CIO) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        }
    }
    // used by Coil for all images (see MainApplication), so the private incident photos get the access token
    single {
        ImageLoader.Builder(androidContext())
            .okHttpClient { OkHttpClient.Builder().addInterceptor(AuthImageInterceptor(get(), get())).build() }
            .build()
    }
}

val dataModule = module {
    single<TokenStore> { TokenPreferences(androidContext()) }
    singleOf(::SessionManager)
    single { IncidentDataStore(androidContext()) }
    single { AuthApi(get(), get(), get()) }
    single { UserApi(get(), get(), get()) }
    single { IncidentApi(get(), get(), get()) }
    single { VehicleApi(get(), get(), get()) }
    singleOf(::DefaultAuthRepository) { bind<AuthRepository>() }
    singleOf(::DefaultUserRepository) { bind<UserRepository>() }
    singleOf(::DefaultIncidentRepository) { bind<IncidentRepository>() }
    singleOf(::DefaultVehicleRepository) { bind<VehicleRepository>() }
}

val viewModelModule = module {
    viewModel { LoginViewModel(get()) }
    viewModel { MyIncidentListViewModel(get(), get(), get(), get(), get(), displayName()) }
    viewModel { MyIncidentDetailViewModel(get(), get()) }
    viewModel { RegisterViewModel(get()) }
    viewModel { ReportIncidentViewModel(get(), get(), get()) }
    viewModel { UserViewModel(get()) }
    viewModel { UserManagementViewModel(get(), get())}
    viewModel { IncidentManagementViewModel(get(), get(), displayName()) }
    viewModel { IncidentDetailViewModel(get(), get()) }
}


// The name shown for a category, status or priority, e.g. "Verkeer"; searching uses it too
private fun Scope.displayName(): (Enum<*>) -> String {
    val context = androidContext()
    return { value -> IncidentDisplayHelper.displayName(context, value) }
}
