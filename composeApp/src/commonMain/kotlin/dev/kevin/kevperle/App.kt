package dev.kevin.kevperle

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.kevin.kevperle.presentation.AppConfig
import dev.kevin.kevperle.presentation.AppController
import dev.kevin.kevperle.presentation.navigation.AppNavigator
import dev.kevin.kevperle.resources.Res
import dev.kevin.kevperle.ui.components.LocalAnimated
import dev.kevin.kevperle.ui.components.LocalUiFeedback
import dev.kevin.kevperle.ui.navigation.AppNavHost
import dev.kevin.kevperle.ui.navigation.LocalEdgeSwipeBack
import dev.kevin.kevperle.ui.theme.PerleTheme
import dev.kevin.kit.i18n.LanguagePreference
import dev.kevin.kit.ui.PlatformServices
import dev.kevin.kit.ui.i18n.LocalizedApp
import org.koin.compose.koinInject

/** Point d'entrée Compose partagé par Android, iOS et le bureau (tests). Koin est démarré par la plateforme. */
@Composable
fun App(
    services: PlatformServices = koinInject(),
    controller: AppController = koinInject(),
    navigator: AppNavigator = koinInject(),
    config: AppConfig = koinInject(),
    language: LanguagePreference = koinInject(),
) {
    LaunchedEffect(Unit) {
        controller.loadSounds { path -> Res.readBytes(path) }
        controller.followMusic()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { controller.onBackground(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { controller.onBackground(false) }
    LocalizedApp(language) {
        PerleTheme {
            CompositionLocalProvider(
                LocalUiFeedback provides controller::uiTap,
                LocalEdgeSwipeBack provides services.edgeSwipeBack,
                LocalAnimated provides !config.fast,
            ) {
                AppNavHost(navigator)
            }
        }
    }
}
