package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = MaplePrimary,
    onPrimary = MapleOnPrimary,
    primaryContainer = MaplePrimaryContainer,
    onPrimaryContainer = MapleOnPrimaryContainer,
    secondary = ButterGold,
    onSecondary = ButterOnSecondary,
    secondaryContainer = ButterContainer,
    onSecondaryContainer = ButterOnContainer,
    tertiary = BasilEmerald,
    onTertiary = BasilOnTertiary,
    tertiaryContainer = BasilContainer,
    onTertiaryContainer = BasilOnContainer,
    background = WarmCanvas,
    onBackground = EspressoInk,
    surface = WarmCanvas,
    onSurface = EspressoInk,
    surfaceVariant = WarmSurfaceMid,
    onSurfaceVariant = EspressoMuted,
    surfaceContainerLowest = PaperWhite,
    surfaceContainerLow = WarmSurfaceLow,
    surfaceContainer = WarmSurfaceMid,
    surfaceContainerHigh = WarmSurfaceHigh,
    surfaceContainerHighest = WarmOutlineVariant,
    outline = WarmOutline,
    outlineVariant = WarmOutlineVariant,
    error = BerryError,
    onError = BerryOnError,
    errorContainer = BerryContainer,
    onErrorContainer = BerryOnContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkMaplePrimary,
    onPrimary = DarkMapleOnPrimary,
    primaryContainer = DarkMapleContainer,
    onPrimaryContainer = DarkMapleOnPrimaryContainer,
    secondary = DarkButterGold,
    onSecondary = DarkButterOnSecondary,
    secondaryContainer = DarkButterContainer,
    onSecondaryContainer = DarkButterOnContainer,
    tertiary = DarkBasilEmerald,
    onTertiary = DarkBasilOnTertiary,
    tertiaryContainer = DarkBasilContainer,
    onTertiaryContainer = DarkBasilOnContainer,
    background = DarkEspressoBg,
    onBackground = DarkEspressoText,
    surface = DarkEspressoBg,
    onSurface = DarkEspressoText,
    surfaceVariant = DarkSurfaceMid,
    onSurfaceVariant = DarkEspressoMuted,
    surfaceContainerLowest = DarkSurfaceLow,
    surfaceContainerLow = DarkSurfaceLow,
    surfaceContainer = DarkSurfaceMid,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = DarkOutlineVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkBerryError,
    onError = DarkBerryOnError,
    errorContainer = DarkBerryContainer,
    onErrorContainer = DarkBerryOnContainer
)

val CartBillShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CartBillTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = CartBillShapes,
        content = content
    )
}
