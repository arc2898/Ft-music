package com.opentune.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import com.opentune.R
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme
import com.opentune.data.settings.PaletteStyleOption
import com.opentune.data.settings.ThemeMode
import com.opentune.data.settings.ThemeSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ThemeSettings.isDark(): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

fun PaletteStyleOption.toPaletteStyle(): PaletteStyle = PaletteStyle.valueOf(name)

/** What makes a scheme: the same four give the same colours, so each is made once. */
private data class SchemeKey(val seed: Color, val dark: Boolean, val amoled: Boolean, val style: PaletteStyle)

/** Recent schemes, touched first out: toggling light/dark or a song's colours back is instant. */
private val schemeCache = object : LinkedHashMap<SchemeKey, androidx.compose.material3.ColorScheme>(8, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<SchemeKey, androidx.compose.material3.ColorScheme>?) = size > 8
}

private fun cachedScheme(key: SchemeKey): androidx.compose.material3.ColorScheme? = synchronized(schemeCache) { schemeCache[key] }

private fun makeScheme(key: SchemeKey): androidx.compose.material3.ColorScheme =
    dynamicColorScheme(seedColor = key.seed, isDark = key.dark, isAmoled = key.amoled, style = key.style)

/**
 * A scheme for these colours, made once and kept: the palette is the same work
 * on every light/dark toggle otherwise. The other side of the toggle is made
 * while this one shows, so switching doesn't wait for it.
 */
@Composable
private fun rememberScheme(seed: Color, dark: Boolean, amoled: Boolean, style: PaletteStyle): androidx.compose.material3.ColorScheme {
    val key = remember(seed, dark, amoled, style) { SchemeKey(seed, dark, amoled, style) }
    val scheme = remember(key) {
        cachedScheme(key) ?: makeScheme(key).also { synchronized(schemeCache) { schemeCache[key] = it } }
    }
    LaunchedEffect(key) {
        withContext(Dispatchers.Default) {
            val other = key.copy(dark = !key.dark)
            if (cachedScheme(other) == null) synchronized(schemeCache) { schemeCache[other] = makeScheme(other) }
        }
    }
    return scheme
}

/**
 * The app theme. The scheme comes from, in order: the playing track's artwork
 * (when that option is on and a color has been read from it), Material You
 * wallpaper colors (Android 12+), or the chosen accent. Color changes animate,
 * so a new track's colors ease in rather than snap.
 */
/** The colour read from the playing song's cover, or null with nothing playing; set whatever the theme follows. */
val LocalArtworkSeed = compositionLocalOf<Color?> { null }

/**
 * The playing song's own accent pair (primary, tertiary) from a scheme seeded
 * by its cover, for small touches that follow the music even when the app's
 * theme doesn't; the theme's own when nothing is playing. Eases between songs.
 */
@Composable
fun songAccents(): Pair<Color, Color> {
    val seed = LocalArtworkSeed.current
    val theme = MaterialTheme.colorScheme
    if (seed == null) return theme.primary to theme.tertiary
    val scheme = rememberScheme(
        seed = seed,
        dark = theme.background.red + theme.background.green + theme.background.blue < 1.5f,
        amoled = false,
        style = PaletteStyle.Vibrant,
    )
    val primary by animateColorAsState(scheme.primary, tween(600), label = "songPrimary")
    val tertiary by animateColorAsState(scheme.tertiary, tween(600), label = "songTertiary")
    return primary to tertiary
}

@Composable
fun OpenTuneTheme(
    settings: ThemeSettings,
    artworkSeed: Color? = null,
    content: @Composable () -> Unit,
) {
    val dark = settings.isDark()
    val seed = artworkSeed?.takeIf { settings.colorFromArtwork }
    val useWallpaper = seed == null && settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val generated = rememberScheme(
        seed = seed ?: Color(settings.seedColor),
        dark = dark,
        amoled = settings.pureBlack,
        style = settings.paletteStyle.toPaletteStyle(),
    )
    val base = if (useWallpaper) {
        val context = LocalContext.current
        remember(context, dark) { if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context) }
    } else {
        generated
    }
    val brandedBase = base.withFtMusicSurfaces(dark)
    val scheme = if (dark && settings.pureBlack) brandedBase.toPureBlack() else brandedBase

    MaterialTheme(
        // A light/dark switch starts a fresh set of colour animations, at their
        // target: the change of mode is one step, not 600 ms of the whole app
        // recomposing every frame. A new song's colours still ease in.
        colorScheme = key(dark) { scheme.animated() },
        typography = rememberAppTypography(settings),
        shapes = AppShapes,
    ) {
        CompositionLocalProvider(
            LocalArtworkSeed provides artworkSeed,
            com.opentune.ui.components.LocalFocusRingColor provides MaterialTheme.colorScheme.primary,
            content = content,
        )
    }
}

/**
 * A dark scheme seeded from artwork, for the full player: it always reads as
 * a dark, immersive surface whatever the app theme is.
 */
@Composable
fun PlayerTheme(seed: Color?, settings: ThemeSettings, neutral: Boolean = false, active: Boolean = true, content: @Composable () -> Unit) {
    val scheme = rememberScheme(
        seed = seed ?: Color(settings.seedColor),
        dark = true,
        amoled = settings.pureBlack,
        style = PaletteStyle.Vibrant,
    )
    val amoled = settings.playerBackground == com.opentune.data.settings.PlayerBackground.AMOLED
    // Keep artwork-derived background tones even when the layout uses white controls.
    val playerScheme = if (neutral) scheme.copy(
        primary = Color.White, onPrimary = Color.Black, secondary = Color.White, tertiary = Color.White,
        background = Color(0xFF202023), surface = Color(0xFF202023), onSurface = Color.White,
        onBackground = Color.White, onSurfaceVariant = Color(0xFFCACACE),
        surfaceContainer = Color(0xFF2B2B2E), surfaceContainerHigh = Color(0xFF36363A),
    ) else scheme
    MaterialTheme(
        colorScheme = if (!active) MaterialTheme.colorScheme else if (amoled) playerScheme.toPureBlack() else playerScheme.animated(),
        typography = rememberAppTypography(settings),
        shapes = AppShapes,
    ) {
        content()
    }
}

/**
 * FT-music's olive-black and soft-lime surfaces. Accent colors remain user,
 * wallpaper, or artwork controlled; these surface tokens establish the fork's brand.
 */
private fun ColorScheme.withFtMusicSurfaces(dark: Boolean): ColorScheme = if (dark) copy(
    background = Color(0xFF0B1008),
    surface = Color(0xFF151D10),
    surfaceVariant = Color(0xFF1F2A17),
    surfaceContainerLowest = Color(0xFF0B1008),
    surfaceContainerLow = Color(0xFF151D10),
    surfaceContainer = Color(0xFF1F2A17),
    surfaceContainerHigh = Color(0xFF2B3A20),
    surfaceContainerHighest = Color(0xFF41552C),
    onSurface = Color(0xFFF5F9EE),
    onBackground = Color(0xFFF5F9EE),
    onSurfaceVariant = Color(0xFFB8C7A6),
    outline = Color(0xFF41552C),
    outlineVariant = Color(0xFF2B3A20),
) else copy(
    background = Color(0xFFF7FAF2),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEEF4E7),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7FAF2),
    surfaceContainer = Color(0xFFEEF4E7),
    surfaceContainerHigh = Color(0xFFE3EBD9),
    surfaceContainerHighest = Color(0xFFC7D6B6),
    onSurface = Color(0xFF1D2916),
    onBackground = Color(0xFF1D2916),
    onSurfaceVariant = Color(0xFF58674D),
    outline = Color(0xFFAEBF9D),
    outlineVariant = Color(0xFFE3EBD9),
)

/**
 * Black backgrounds with neutral gray cards, so color comes only from the
 * accent and the artwork, never from tinted surfaces.
 */
private fun ColorScheme.toPureBlack(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceVariant = Color(0xFF242426),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0E0E0F),
    surfaceContainer = Color(0xFF1B1B1D),
    surfaceContainerHigh = Color(0xFF232325),
    surfaceContainerHighest = Color(0xFF2D2D30),
    onSurface = Color(0xFFF2F2F3),
    onBackground = Color(0xFFF2F2F3),
    onSurfaceVariant = Color(0xFF9A9AA0),
    outline = Color(0xFF4A4A4F),
    outlineVariant = Color(0xFF2E2E32),
)

/** The scheme with every colour easing to its new value, so a change of seed fades rather than snaps. */
@Composable
internal fun ColorScheme.animated(): ColorScheme {
    val spec = tween<Color>(durationMillis = 600)
    @Composable
    fun Color.a() = animateColorAsState(this, spec, label = "scheme").value
    return copy(
        primary = primary.a(),
        onPrimary = onPrimary.a(),
        primaryContainer = primaryContainer.a(),
        onPrimaryContainer = onPrimaryContainer.a(),
        secondary = secondary.a(),
        onSecondary = onSecondary.a(),
        secondaryContainer = secondaryContainer.a(),
        onSecondaryContainer = onSecondaryContainer.a(),
        tertiary = tertiary.a(),
        tertiaryContainer = tertiaryContainer.a(),
        onTertiaryContainer = onTertiaryContainer.a(),
        background = background.a(),
        onBackground = onBackground.a(),
        surface = surface.a(),
        onSurface = onSurface.a(),
        surfaceVariant = surfaceVariant.a(),
        onSurfaceVariant = onSurfaceVariant.a(),
        surfaceContainerLowest = surfaceContainerLowest.a(),
        surfaceContainerLow = surfaceContainerLow.a(),
        surfaceContainer = surfaceContainer.a(),
        surfaceContainerHigh = surfaceContainerHigh.a(),
        surfaceContainerHighest = surfaceContainerHighest.a(),
        outline = outline.a(),
        outlineVariant = outlineVariant.a(),
    )
}

private val baseType = Typography()

/**
 * Outfit, OpenTune's typeface: a geometric sans with round, open letters
 * (SIL Open Font License; see third_party/outfit). One variable font file,
 * instanced at the weights the app uses.
 */
@OptIn(ExperimentalTextApi::class)
val Outfit = FontFamily(
    listOf(300, 400, 500, 600, 700, 800).map { w ->
        Font(R.font.outfit_variable, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    },
)

private fun TextStyle.outfit(weight: FontWeight? = null, spacing: Float? = null) =
    copy(fontFamily = Outfit, fontWeight = weight ?: fontWeight, letterSpacing = spacing?.sp ?: letterSpacing)

val AppTypography = Typography(
    displayLarge = baseType.displayLarge.outfit(FontWeight.Bold, -1.2f),
    displayMedium = baseType.displayMedium.outfit(FontWeight.Bold, -1f),
    displaySmall = baseType.displaySmall.outfit(FontWeight.Bold, -0.6f),
    headlineLarge = baseType.headlineLarge.outfit(FontWeight.Bold, -0.4f),
    headlineMedium = baseType.headlineMedium.outfit(FontWeight.SemiBold, -0.3f),
    headlineSmall = baseType.headlineSmall.outfit(FontWeight.SemiBold, -0.2f),
    titleLarge = baseType.titleLarge.outfit(FontWeight.SemiBold, -0.1f),
    titleMedium = baseType.titleMedium.outfit(FontWeight.Medium),
    titleSmall = baseType.titleSmall.outfit(FontWeight.Medium),
    bodyLarge = baseType.bodyLarge.outfit(),
    bodyMedium = baseType.bodyMedium.outfit(),
    bodySmall = baseType.bodySmall.outfit(),
    labelLarge = baseType.labelLarge.outfit(FontWeight.Medium),
    labelMedium = baseType.labelMedium.outfit(FontWeight.Medium),
    labelSmall = baseType.labelSmall.outfit(FontWeight.Medium),
)

/** Large, heavy lyric lines, read at a glance from arm's length. */
val LyricsTextStyle = TextStyle(
    fontFamily = Outfit,
    fontSize = 34.sp,
    lineHeight = 41.sp,
    fontWeight = FontWeight.ExtraBold,
    letterSpacing = (-0.6).sp,
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun rememberSeedSwatches(colors: List<Int>): List<Color> = remember(colors) { colors.map { Color(it) } }

/** System sans avoids thin OEM/variable-font rendering; imported files fall back safely if removed. */
@Composable
internal fun rememberAppFont(settings: ThemeSettings): FontFamily {
    val context = LocalContext.current
    return remember(settings.font, settings.customFontId) {
        when (settings.font) {
            com.opentune.data.settings.AppFont.SYSTEM -> FontFamily.SansSerif
            com.opentune.data.settings.AppFont.OUTFIT -> Outfit
            com.opentune.data.settings.AppFont.SERIF -> FontFamily.Serif
            com.opentune.data.settings.AppFont.MONO -> FontFamily.Monospace
            com.opentune.data.settings.AppFont.CUSTOM -> runCatching {
                val file = requireNotNull(ImportedFonts.file(context, settings.customFontId))
                FontFamily(requireNotNull(android.graphics.Typeface.Builder(file).build()))
            }.getOrDefault(FontFamily.SansSerif)
        }
    }
}

@Composable
private fun rememberAppTypography(settings: ThemeSettings): Typography {
    val family = rememberAppFont(settings)
    return remember(family, settings.textWeight) {
        fun TextStyle.readable() = copy(fontFamily = family,
            fontWeight = FontWeight(maxOf(fontWeight?.weight ?: 400, settings.textWeight.minimum)))
        AppTypography.run { copy(
            displayLarge = displayLarge.readable(), displayMedium = displayMedium.readable(), displaySmall = displaySmall.readable(),
            headlineLarge = headlineLarge.readable(), headlineMedium = headlineMedium.readable(), headlineSmall = headlineSmall.readable(),
            titleLarge = titleLarge.readable(), titleMedium = titleMedium.readable(), titleSmall = titleSmall.readable(),
            bodyLarge = bodyLarge.readable(), bodyMedium = bodyMedium.readable(), bodySmall = bodySmall.readable(),
            labelLarge = labelLarge.readable(), labelMedium = labelMedium.readable(), labelSmall = labelSmall.readable(),
        ) }
    }
}
