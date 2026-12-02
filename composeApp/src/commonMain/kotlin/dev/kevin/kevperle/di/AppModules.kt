package dev.kevin.kevperle.di

import dev.kevin.kevperle.data.repository.ProgressRepositoryImpl
import dev.kevin.kevperle.data.time.SystemCalendar
import dev.kevin.kevperle.domain.repository.Calendar
import dev.kevin.kevperle.domain.repository.ProgressRepository
import dev.kevin.kevperle.domain.usecase.ObserveProgressUseCase
import dev.kevin.kevperle.domain.usecase.RecordDailyWinUseCase
import dev.kevin.kevperle.domain.usecase.RecordWinUseCase
import dev.kevin.kevperle.domain.usecase.ResetProgressUseCase
import dev.kevin.kevperle.domain.usecase.SaveDailyRunUseCase
import dev.kevin.kevperle.domain.usecase.SaveRunUseCase
import dev.kevin.kevperle.domain.usecase.TodayUseCase
import dev.kevin.kevperle.domain.usecase.UpdateSettingsUseCase
import dev.kevin.kevperle.game.GameDeps
import dev.kevin.kevperle.game.GameMode
import dev.kevin.kevperle.presentation.AppConfig
import dev.kevin.kevperle.presentation.AppController
import dev.kevin.kevperle.presentation.GameClock
import dev.kevin.kevperle.presentation.album.AlbumViewModel
import dev.kevin.kevperle.presentation.feedback.GameFeedback
import dev.kevin.kevperle.presentation.game.GameViewModel
import dev.kevin.kevperle.presentation.home.HomeViewModel
import dev.kevin.kevperle.presentation.navigation.AppNavigator
import dev.kevin.kevperle.presentation.settings.SettingsViewModel
import dev.kevin.kevperle.scene.Timing
import dev.kevin.kit.i18n.LanguagePreference
import dev.kevin.kit.ui.PlatformServices
import kotlinx.coroutines.Dispatchers
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** Services du système fournis par la plateforme (stockage, vibrations, sons) et réglages de lancement. */
fun platformModule(
    services: PlatformServices,
    config: AppConfig,
): Module =
    module {
        single { services }
        single { services.store }
        single { LanguagePreference(services.store) }
        single { services.haptics }
        single { services.sounds }
        single { config }
    }

val dataModule: Module =
    module {
        single<ProgressRepository> { ProgressRepositoryImpl(get()) }
        single<Calendar> { SystemCalendar() }
    }

val domainModule: Module =
    module {
        factory { ObserveProgressUseCase(get()) }
        factory { SaveRunUseCase(get()) }
        factory { SaveDailyRunUseCase(get()) }
        factory { RecordWinUseCase(get()) }
        factory { RecordDailyWinUseCase(get()) }
        factory { UpdateSettingsUseCase(get()) }
        factory { ResetProgressUseCase(get()) }
        factory { TodayUseCase(get()) }
    }

val presentationModule: Module =
    module {
        single { AppNavigator() }
        single { GameClock() }
        single {
            val progress = get<ObserveProgressUseCase>()
            GameFeedback(get(), get()) { progress().value.settings }
        }
        single { AppController(get(), get(), get()) }
        factory {
            val clock = get<GameClock>()
            GameDeps(
                observeProgress = get(),
                saveRun = get(),
                saveDailyRun = get(),
                recordWin = get(),
                recordDailyWin = get(),
                feedback = get<GameFeedback>(),
                timing = if (get<AppConfig>().fast) Timing.INSTANT else Timing(),
                clock = clock::now,
                solver = Dispatchers.Default,
            )
        }
        viewModel { HomeViewModel(get(), get(), get(), get()) }
        viewModel { SettingsViewModel(get(), get(), get(), get(), get()) }
        viewModel { AlbumViewModel(get(), get()) }
        viewModel { (mode: GameMode) -> GameViewModel(mode, get(), get(), get(), get()) }
    }

/** Tous les modules de l'appli. */
fun appModules(
    services: PlatformServices,
    config: AppConfig,
): List<Module> = listOf(platformModule(services, config), dataModule, domainModule, presentationModule)
