package incident.client.di

import incident.client.data.api.AiApi
import incident.client.data.api.AuthApi
import incident.client.data.api.IncidentApi
import incident.client.data.api.ServerConfig
import incident.client.data.api.SessionManager
import incident.client.data.api.UserApi
import incident.client.data.api.VehicleApi
import incident.client.data.local.Connectivity
import incident.client.data.local.LocalIncidentStore
import incident.client.data.repository.CachingUserRepository
import incident.client.data.repository.OfflineIncidentRepository
import incident.client.data.sync.SyncManager
import incident.client.data.sync.SyncTrigger
import incident.client.data.repository.AiRepository
import incident.client.data.repository.DefaultAiRepository
import incident.client.data.repository.AuthRepository
import incident.client.data.repository.DefaultAuthRepository
import incident.client.data.repository.DefaultIncidentRepository
import incident.client.data.repository.DefaultUserRepository
import incident.client.data.repository.DefaultVehicleRepository
import incident.client.data.repository.IncidentRepository
import incident.client.data.repository.UserRepository
import incident.client.data.repository.VehicleRepository
import incident.client.data.store.IncidentDataStore
import incident.client.data.store.TokenPreferences
import incident.client.data.store.TokenStore
import incident.client.platform.createHttpClient
import incident.client.platform.platformModule
import incident.client.util.DisplayNames
import incident.client.viewmodel.IncidentDetailViewModel
import incident.client.viewmodel.IncidentManagementViewModel
import incident.client.viewmodel.LoginViewModel
import incident.client.viewmodel.MyIncidentDetailViewModel
import incident.client.viewmodel.MyIncidentListViewModel
import incident.client.viewmodel.RegisterViewModel
import incident.client.viewmodel.ReportIncidentViewModel
import incident.client.viewmodel.StatisticsViewModel
import incident.client.viewmodel.UserManagementViewModel
import incident.client.viewmodel.UserViewModel
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.core.scope.Scope
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module

/** Qualifier of the server-only [IncidentRepository], below the offline one. */
val REMOTE = named("remote")

/** Qualifier of the [incident.client.platform.KeyValueStore] holding the tokens. */
val USER_PREFS = named("user_prefs")

/** Qualifier of the [incident.client.platform.KeyValueStore] holding the selected incident. */
val INCIDENT_DATA = named("incident_data")

/** The backend address; each app passes its own (Android: res/values/config.xml). */
fun configModule(serverUrl: String) = module {
    single { ServerConfig(serverUrl) }
}

val networkModule = module {
    // the API client; the engine is chosen per platform (createHttpClient)
    single {
        createHttpClient {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        }
    }
}

val dataModule = module {
    single<TokenStore> { TokenPreferences(get(USER_PREFS), get()) }
    singleOf(::SessionManager)
    single { IncidentDataStore(get(INCIDENT_DATA)) }
    single { DisplayNames() }
    single { AuthApi(get(), get(), get()) }
    single { UserApi(get(), get(), get()) }
    single { IncidentApi(get(), get(), get()) }
    single { VehicleApi(get(), get(), get()) }
    single { AiApi(get(), get(), get()) }
    singleOf(::DefaultAuthRepository) { bind<AuthRepository>() }
    // offline support: the local Room database (IncidentDatabase, from the platform module), what was
    // loaded and what still has to be sent; the repositories fall back on it without a connection
    single { LocalIncidentStore(get()) }
    single { Connectivity() }
    single { SyncTrigger() }
    single<IncidentRepository>(REMOTE) { DefaultIncidentRepository(get()) }
    single<IncidentRepository> { OfflineIncidentRepository(get(REMOTE), get(), get(), get(), get()) }
    single { SyncManager(get(REMOTE), get(), get(), get()) }
    single<UserRepository> { CachingUserRepository(DefaultUserRepository(get()), get(), get()) }
    singleOf(::DefaultVehicleRepository) { bind<VehicleRepository>() }
    singleOf(::DefaultAiRepository) { bind<AiRepository>() }
}

val viewModelModule = module {
    viewModel { LoginViewModel(get()) }
    viewModel { MyIncidentListViewModel(get(), get(), get(), get(), get(), get(), displayName()) }
    viewModel { MyIncidentDetailViewModel(get(), get()) }
    viewModel { RegisterViewModel(get()) }
    viewModel { ReportIncidentViewModel(get(), get(), get(), get()) }
    viewModel { UserViewModel(get()) }
    viewModel { UserManagementViewModel(get(), get())}
    viewModel { IncidentManagementViewModel(get(), get(), displayName()) }
    viewModel { IncidentDetailViewModel(get(), get(), get()) }
    viewModel { StatisticsViewModel(get(), get(), get()) }
}

// The name shown for a category, status or priority, e.g. "Verkeer"; searching uses it too
private fun Scope.displayName(): (Enum<*>) -> String {
    val names = get<DisplayNames>()
    return { value -> names(value) }
}

/** All Koin modules of the client, platform implementations included. */
fun appModules(serverUrl: String): List<Module> =
    listOf(platformModule, configModule(serverUrl), networkModule, dataModule, viewModelModule)

/**
 * Starts Koin once. Each app entry point calls this before showing the UI, with the address of the
 * backend; Android also passes `androidContext(...)` through [platformConfig].
 */
fun initKoin(serverUrl: String, platformConfig: KoinAppDeclaration = {}) {
    startKoin {
        platformConfig()
        modules(appModules(serverUrl))
    }
}
