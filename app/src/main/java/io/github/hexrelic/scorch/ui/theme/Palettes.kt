package io.github.hexrelic.scorch.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Palettes are declared as literal hex so they can be audited against the upstream reference
 * without running the app. Edit any of these to retune a theme; nothing else needs to change.
 *
 *  - Catppuccin Macchiato / Latte: github.com/catppuccin/catppuccin (MIT)
 *  - Nord: nordtheme.com (MIT)
 *  - Starfield: local palette, deep space navy with an amber accent
 */
private object Catppuccin {
    // Macchiato
    val base = Color(0xFF24273A)
    val mantle = Color(0xFF1E2030)
    val crust = Color(0xFF181926)
    val surface0 = Color(0xFF363A4F)
    val surface1 = Color(0xFF494D64)
    val surface2 = Color(0xFF5B6078)
    val overlay0 = Color(0xFF6E738D)
    val text = Color(0xFFCAD3F5)
    val subtext0 = Color(0xFFA5ADCB)
    val blue = Color(0xFF8AADF4)
    val lavender = Color(0xFFB7BDF8)
    val mauve = Color(0xFFC6A0F6)
    val peach = Color(0xFFF5A97F)
    val red = Color(0xFFED8796)
    val teal = Color(0xFF8BD5CA)

    // Latte
    val lBase = Color(0xFFEFF1F5)
    val lMantle = Color(0xFFE6E9EF)
    val lCrust = Color(0xFFDCE0E8)
    val lSurface0 = Color(0xFFCCD0DA)
    val lSurface1 = Color(0xFFBCC0CC)
    val lOverlay0 = Color(0xFF9CA0B0)
    val lText = Color(0xFF4C4F69)
    val lSubtext0 = Color(0xFF6C6F85)
    val lBlue = Color(0xFF1E66F5)
    val lLavender = Color(0xFF7287FD)
    val lMauve = Color(0xFF8839EF)
    val lPeach = Color(0xFFFE640B)
    val lRed = Color(0xFFD20F39)
    val lTeal = Color(0xFF179299)
}

private object Nord {
    val n0 = Color(0xFF2E3440)
    val n1 = Color(0xFF3B4252)
    val n2 = Color(0xFF434C5E)
    val n3 = Color(0xFF4C566A)
    val n4 = Color(0xFFD8DEE9)
    val n5 = Color(0xFFE5E9F0)
    val n6 = Color(0xFFECEFF4)
    val n7 = Color(0xFF8FBCBB)
    val n8 = Color(0xFF88C0D0)
    val n9 = Color(0xFF81A1C1)
    val n10 = Color(0xFF5E81AC)
    val n11 = Color(0xFFBF616A)
    val n12 = Color(0xFFD08770)
    val n15 = Color(0xFFB48EAD)
}

private object Starfield {
    val void = Color(0xFF080B12)
    val deep = Color(0xFF0D1119)
    val hull = Color(0xFF151B26)
    val plate = Color(0xFF1E2634)
    val rim = Color(0xFF2C3646)
    val text = Color(0xFFE3E8F2)
    val dim = Color(0xFF9AA6BC)
    val amber = Color(0xFFF0A868)
    val ion = Color(0xFF6FA8DC)
    val plasma = Color(0xFFB8A1E3)
    val alert = Color(0xFFE0655F)

    val lPaper = Color(0xFFF4F1EA)
    val lCard = Color(0xFFEAE5DA)
    val lRim = Color(0xFFD6CFC0)
    val lInk = Color(0xFF2A2620)
    val lDim = Color(0xFF5F594E)
    val lAmber = Color(0xFFB56A18)
    val lIon = Color(0xFF2C6394)
    val lPlasma = Color(0xFF6B4EA8)
    val lAlert = Color(0xFFB03A34)
}

private fun black(amoled: Boolean, fallback: Color) = if (amoled) Color.Black else fallback

fun catppuccinDark(amoled: Boolean): ColorScheme = darkColorScheme(
    primary = Catppuccin.peach,
    onPrimary = Catppuccin.crust,
    primaryContainer = Catppuccin.surface1,
    onPrimaryContainer = Catppuccin.peach,
    secondary = Catppuccin.blue,
    onSecondary = Catppuccin.crust,
    secondaryContainer = Catppuccin.surface0,
    onSecondaryContainer = Catppuccin.blue,
    tertiary = Catppuccin.mauve,
    onTertiary = Catppuccin.crust,
    tertiaryContainer = Catppuccin.surface0,
    onTertiaryContainer = Catppuccin.lavender,
    error = Catppuccin.red,
    onError = Catppuccin.crust,
    errorContainer = Color(0xFF4A2530),
    onErrorContainer = Catppuccin.red,
    background = black(amoled, Catppuccin.base),
    onBackground = Catppuccin.text,
    surface = black(amoled, Catppuccin.base),
    onSurface = Catppuccin.text,
    surfaceVariant = Catppuccin.surface0,
    onSurfaceVariant = Catppuccin.subtext0,
    surfaceContainerLowest = black(amoled, Catppuccin.crust),
    surfaceContainerLow = black(amoled, Catppuccin.mantle),
    surfaceContainer = if (amoled) Color(0xFF0A0A0A) else Catppuccin.mantle,
    surfaceContainerHigh = if (amoled) Color(0xFF141414) else Catppuccin.surface0,
    surfaceContainerHighest = if (amoled) Color(0xFF1C1C1C) else Catppuccin.surface1,
    surfaceDim = black(amoled, Catppuccin.crust),
    surfaceBright = Catppuccin.surface1,
    outline = Catppuccin.overlay0,
    outlineVariant = Catppuccin.surface2,
    inverseSurface = Catppuccin.text,
    inverseOnSurface = Catppuccin.base,
    inversePrimary = Catppuccin.lPeach,
    scrim = Color(0xFF000000),
)

fun catppuccinLight(): ColorScheme = lightColorScheme(
    primary = Catppuccin.lPeach,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE0CC),
    onPrimaryContainer = Color(0xFF6A2A00),
    secondary = Catppuccin.lBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD9E2FF),
    onSecondaryContainer = Color(0xFF0A2A6B),
    tertiary = Catppuccin.lMauve,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEBDCFF),
    onTertiaryContainer = Color(0xFF3B1670),
    error = Catppuccin.lRed,
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD8),
    onErrorContainer = Color(0xFF5C0715),
    background = Catppuccin.lBase,
    onBackground = Catppuccin.lText,
    surface = Catppuccin.lBase,
    onSurface = Catppuccin.lText,
    surfaceVariant = Catppuccin.lSurface0,
    onSurfaceVariant = Catppuccin.lSubtext0,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Catppuccin.lMantle,
    surfaceContainer = Catppuccin.lMantle,
    surfaceContainerHigh = Catppuccin.lCrust,
    surfaceContainerHighest = Catppuccin.lSurface0,
    surfaceDim = Catppuccin.lCrust,
    surfaceBright = Color.White,
    outline = Catppuccin.lOverlay0,
    outlineVariant = Catppuccin.lSurface1,
    inverseSurface = Catppuccin.lText,
    inverseOnSurface = Catppuccin.lBase,
    inversePrimary = Catppuccin.peach,
    scrim = Color(0xFF000000),
)

fun nordDark(amoled: Boolean): ColorScheme = darkColorScheme(
    primary = Nord.n8,
    onPrimary = Nord.n0,
    primaryContainer = Nord.n2,
    onPrimaryContainer = Nord.n8,
    secondary = Nord.n9,
    onSecondary = Nord.n0,
    secondaryContainer = Nord.n1,
    onSecondaryContainer = Nord.n9,
    tertiary = Nord.n15,
    onTertiary = Nord.n0,
    tertiaryContainer = Nord.n1,
    onTertiaryContainer = Nord.n15,
    error = Nord.n11,
    onError = Nord.n6,
    errorContainer = Color(0xFF4A2A2E),
    onErrorContainer = Nord.n11,
    background = black(amoled, Nord.n0),
    onBackground = Nord.n4,
    surface = black(amoled, Nord.n0),
    onSurface = Nord.n4,
    surfaceVariant = Nord.n1,
    onSurfaceVariant = Color(0xFFB6BFCE),
    surfaceContainerLowest = black(amoled, Color(0xFF272C36)),
    surfaceContainerLow = black(amoled, Color(0xFF2B303B)),
    surfaceContainer = if (amoled) Color(0xFF0A0A0A) else Nord.n1,
    surfaceContainerHigh = if (amoled) Color(0xFF141414) else Nord.n2,
    surfaceContainerHighest = if (amoled) Color(0xFF1C1C1C) else Nord.n3,
    surfaceDim = black(amoled, Color(0xFF23272F)),
    surfaceBright = Nord.n3,
    outline = Nord.n3,
    outlineVariant = Nord.n2,
    inverseSurface = Nord.n5,
    inverseOnSurface = Nord.n0,
    inversePrimary = Nord.n10,
    scrim = Color(0xFF000000),
)

fun nordLight(): ColorScheme = lightColorScheme(
    primary = Nord.n10,
    onPrimary = Nord.n6,
    primaryContainer = Color(0xFFD3E0EE),
    onPrimaryContainer = Color(0xFF14293F),
    secondary = Color(0xFF4C7391),
    onSecondary = Nord.n6,
    secondaryContainer = Color(0xFFDCE6F0),
    onSecondaryContainer = Color(0xFF17303F),
    tertiary = Color(0xFF8B5F84),
    onTertiary = Nord.n6,
    tertiaryContainer = Color(0xFFF0DFEE),
    onTertiaryContainer = Color(0xFF3B2337),
    error = Color(0xFF9E4048),
    onError = Nord.n6,
    errorContainer = Color(0xFFF6DADC),
    onErrorContainer = Color(0xFF43151A),
    background = Nord.n6,
    onBackground = Nord.n0,
    surface = Nord.n6,
    onSurface = Nord.n0,
    surfaceVariant = Nord.n5,
    onSurfaceVariant = Nord.n3,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF3F5F8),
    surfaceContainer = Nord.n5,
    surfaceContainerHigh = Color(0xFFDCE2EB),
    surfaceContainerHighest = Nord.n4,
    surfaceDim = Nord.n4,
    surfaceBright = Color.White,
    outline = Color(0xFF8B94A3),
    outlineVariant = Nord.n4,
    inverseSurface = Nord.n0,
    inverseOnSurface = Nord.n6,
    inversePrimary = Nord.n8,
    scrim = Color(0xFF000000),
)

fun starfieldDark(amoled: Boolean): ColorScheme = darkColorScheme(
    primary = Starfield.amber,
    onPrimary = Starfield.void,
    primaryContainer = Starfield.rim,
    onPrimaryContainer = Starfield.amber,
    secondary = Starfield.ion,
    onSecondary = Starfield.void,
    secondaryContainer = Starfield.plate,
    onSecondaryContainer = Starfield.ion,
    tertiary = Starfield.plasma,
    onTertiary = Starfield.void,
    tertiaryContainer = Starfield.plate,
    onTertiaryContainer = Starfield.plasma,
    error = Starfield.alert,
    onError = Starfield.void,
    errorContainer = Color(0xFF3F1D1B),
    onErrorContainer = Starfield.alert,
    background = black(amoled, Starfield.void),
    onBackground = Starfield.text,
    surface = black(amoled, Starfield.void),
    onSurface = Starfield.text,
    surfaceVariant = Starfield.plate,
    onSurfaceVariant = Starfield.dim,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = black(amoled, Starfield.deep),
    surfaceContainer = if (amoled) Color(0xFF0A0A0A) else Starfield.hull,
    surfaceContainerHigh = if (amoled) Color(0xFF141414) else Starfield.plate,
    surfaceContainerHighest = if (amoled) Color(0xFF1C1C1C) else Starfield.rim,
    surfaceDim = Color.Black,
    surfaceBright = Starfield.rim,
    outline = Color(0xFF3E4A5C),
    outlineVariant = Starfield.rim,
    inverseSurface = Starfield.text,
    inverseOnSurface = Starfield.void,
    inversePrimary = Starfield.lAmber,
    scrim = Color(0xFF000000),
)

fun starfieldLight(): ColorScheme = lightColorScheme(
    primary = Starfield.lAmber,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF6E3CB),
    onPrimaryContainer = Color(0xFF4A2A05),
    secondary = Starfield.lIon,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD8E4F0),
    onSecondaryContainer = Color(0xFF10293F),
    tertiary = Starfield.lPlasma,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE6DDF6),
    onTertiaryContainer = Color(0xFF2E1D52),
    error = Starfield.lAlert,
    onError = Color.White,
    errorContainer = Color(0xFFF7DBD9),
    onErrorContainer = Color(0xFF44120F),
    background = Starfield.lPaper,
    onBackground = Starfield.lInk,
    surface = Starfield.lPaper,
    onSurface = Starfield.lInk,
    surfaceVariant = Starfield.lCard,
    onSurfaceVariant = Starfield.lDim,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8F5EF),
    surfaceContainer = Starfield.lCard,
    surfaceContainerHigh = Color(0xFFE1DBCE),
    surfaceContainerHighest = Starfield.lRim,
    surfaceDim = Starfield.lRim,
    surfaceBright = Color.White,
    outline = Color(0xFF8C8577),
    outlineVariant = Starfield.lRim,
    inverseSurface = Starfield.lInk,
    inverseOnSurface = Starfield.lPaper,
    inversePrimary = Starfield.amber,
    scrim = Color(0xFF000000),
)

fun classicDark(amoled: Boolean): ColorScheme = darkColorScheme(
    primary = Color(0xFFB9C3FF),
    onPrimary = Color(0xFF1B2678),
    primaryContainer = Color(0xFF333E90),
    onPrimaryContainer = Color(0xFFDEE0FF),
    secondary = Color(0xFFC3C5DD),
    onSecondary = Color(0xFF2C2F42),
    secondaryContainer = Color(0xFF424659),
    onSecondaryContainer = Color(0xFFDFE1F9),
    tertiary = Color(0xFFE5BAD7),
    onTertiary = Color(0xFF44263D),
    tertiaryContainer = Color(0xFF5C3C55),
    onTertiaryContainer = Color(0xFFFFD7F0),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = black(amoled, Color(0xFF121318)),
    onBackground = Color(0xFFE3E1E9),
    surface = black(amoled, Color(0xFF121318)),
    onSurface = Color(0xFFE3E1E9),
    surfaceVariant = Color(0xFF45464F),
    onSurfaceVariant = Color(0xFFC6C5D0),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = black(amoled, Color(0xFF1A1B21)),
    surfaceContainer = if (amoled) Color(0xFF0A0A0A) else Color(0xFF1E1F25),
    surfaceContainerHigh = if (amoled) Color(0xFF141414) else Color(0xFF282A2F),
    surfaceContainerHighest = if (amoled) Color(0xFF1C1C1C) else Color(0xFF33353A),
    surfaceDim = Color(0xFF121318),
    surfaceBright = Color(0xFF38393F),
    outline = Color(0xFF90909A),
    outlineVariant = Color(0xFF45464F),
    inverseSurface = Color(0xFFE3E1E9),
    inverseOnSurface = Color(0xFF2F3036),
    inversePrimary = Color(0xFF4B56A9),
    scrim = Color(0xFF000000),
)

fun classicLight(): ColorScheme = lightColorScheme(
    primary = Color(0xFF4B56A9),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDEE0FF),
    onPrimaryContainer = Color(0xFF00105C),
    secondary = Color(0xFF5A5D72),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDFE1F9),
    onSecondaryContainer = Color(0xFF171A2C),
    tertiary = Color(0xFF76546D),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFD7F0),
    onTertiaryContainer = Color(0xFF2C1228),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFBF8FF),
    onBackground = Color(0xFF1B1B21),
    surface = Color(0xFFFBF8FF),
    onSurface = Color(0xFF1B1B21),
    surfaceVariant = Color(0xFFE3E1EC),
    onSurfaceVariant = Color(0xFF45464F),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF5F2FA),
    surfaceContainer = Color(0xFFEFEDF4),
    surfaceContainerHigh = Color(0xFFE9E7EF),
    surfaceContainerHighest = Color(0xFFE3E1E9),
    surfaceDim = Color(0xFFDBD9E0),
    surfaceBright = Color(0xFFFBF8FF),
    outline = Color(0xFF767680),
    outlineVariant = Color(0xFFC6C5D0),
    inverseSurface = Color(0xFF303036),
    inverseOnSurface = Color(0xFFF2F0F7),
    inversePrimary = Color(0xFFB9C3FF),
    scrim = Color(0xFF000000),
)
