package dev.kevin.kevperle.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

/** Thème du jeu : crème, encre brune, vert émeraude pour agir ; Material 3 pour les composants système. */
@Composable
fun PerleTheme(content: @Composable () -> Unit) {
    val scheme =
        lightColorScheme(
            primary = PerleColors.Action,
            onPrimary = PerleColors.White,
            secondary = PerleColors.Sun,
            onSecondary = PerleColors.Ink,
            background = PerleColors.Sand,
            onBackground = PerleColors.Ink,
            surface = PerleColors.Paper,
            onSurface = PerleColors.Ink,
            surfaceVariant = PerleColors.SandDeep,
            onSurfaceVariant = PerleColors.InkSoft,
            outline = PerleColors.SandLine,
            error = PerleColors.Danger,
        )
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalPerleTypography provides perleTypography(), content = content)
    }
}

/** Accès court aux styles du jeu : `PerleTheme.type.title`. */
object PerleTheme {
    val type: PerleTypography
        @Composable @ReadOnlyComposable
        get() = LocalPerleTypography.current
}
