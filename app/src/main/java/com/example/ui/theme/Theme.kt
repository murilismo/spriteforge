package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class StudioExtras(
    val border: Color = FerroClaro,
    val borderSoft: Color = Ferro,
    val surfaceDeep: Color = CarvaoProfundo,
    val surfaceElevated: Color = CarvaoElevado,
    val checkerA: Color = CheckerDarkA,
    val checkerB: Color = CheckerDarkB,
    val checkerLightA: Color = CheckerLightA,
    val checkerLightB: Color = CheckerLightB,
    val textTertiary: Color = AcoFosco,
    val mintSoft: Color = BrasaEscura,
    val violetSoft: Color = BrasaVivaEscura,
    val amberSoft: Color = BrasaEscura,
    val coralSoft: Color = CrimsonErrorDark
)

val LocalStudioExtras = staticCompositionLocalOf { StudioExtras() }

private val ForgeDarkColorScheme = darkColorScheme(
    primary = Brasa,
    onPrimary = Color(0xFF1A0900),
    primaryContainer = BrasaEscura,
    onPrimaryContainer = BrasaViva,
    secondary = BrasaViva,
    onSecondary = Color(0xFF211100),
    secondaryContainer = BrasaVivaEscura,
    onSecondaryContainer = Color(0xFFFFD39C),
    tertiary = Aco,
    onTertiary = Color(0xFF121417),
    tertiaryContainer = AcoEscuro,
    onTertiaryContainer = AcoClaro,
    background = CarvaoProfundo,
    onBackground = AcoClaro,
    surface = Carvao,
    onSurface = AcoClaro,
    surfaceVariant = Ferro,
    onSurfaceVariant = AcoFosco,
    surfaceContainerLowest = CarvaoProfundo,
    surfaceContainerLow = Color(0xFF100D0B),
    surfaceContainer = Carvao,
    surfaceContainerHigh = CarvaoElevado,
    surfaceContainerHighest = Ferro,
    outline = FerroClaro,
    outlineVariant = Ferro,
    error = CrimsonError,
    onError = Color(0xFF2D060A),
    errorContainer = CrimsonErrorDark,
    onErrorContainer = Color(0xFFFFC1C6)
)

private val SpriteForgeShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun SpriteForgeTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalStudioExtras provides StudioExtras()) {
        MaterialTheme(
            colorScheme = ForgeDarkColorScheme,
            typography = SpriteForgeTypography,
            shapes = SpriteForgeShapes,
            content = content
        )
    }
}

object StudioTheme {
    val extras: StudioExtras
        @Composable get() = LocalStudioExtras.current
}
