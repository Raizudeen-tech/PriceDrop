package com.pricedrop.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.pricedrop.app.data.model.AppColorPalette

// ─────────────────────────────────────────────────────────────────────────────
// Curated Designer Color Palettes — Professional + Fun, Solid Tones (No Gradients)
// ─────────────────────────────────────────────────────────────────────────────

data class PalettePreview(
  val palette: AppColorPalette,
  val primarySwatch: Color,
  val secondarySwatch: Color,
  val tertiarySwatch: Color,
)

val PaletteSwatches: List<PalettePreview> = listOf(
  PalettePreview(AppColorPalette.OCEAN_BLUE,    Color(0xFF1A73E8), Color(0xFF0F9D58), Color(0xFFE85D3F)),
  PalettePreview(AppColorPalette.EMERALD_FRESH, Color(0xFF0D8A5A), Color(0xFF1A73E8), Color(0xFFE59500)),
  PalettePreview(AppColorPalette.SUNSET_CORAL,  Color(0xFFE04F33), Color(0xFF00838F), Color(0xFFF5A623)),
  PalettePreview(AppColorPalette.ROYAL_INDIGO,  Color(0xFF3949AB), Color(0xFF00897B), Color(0xFFE53935)),
  PalettePreview(AppColorPalette.BERRY_PLUM,    Color(0xFFD81B60), Color(0xFF00897B), Color(0xFFF9A825)),
  PalettePreview(AppColorPalette.DYNAMIC_WALLPAPER, Color(0xFF607D8B), Color(0xFF455A64), Color(0xFF90A4AE)),
)

fun schemeForPalette(palette: AppColorPalette, darkTheme: Boolean): ColorScheme {
  return when (palette) {
    AppColorPalette.OCEAN_BLUE, AppColorPalette.DYNAMIC_WALLPAPER ->
      if (darkTheme) OceanDark else OceanLight
    AppColorPalette.EMERALD_FRESH ->
      if (darkTheme) MintDark else MintLight
    AppColorPalette.SUNSET_CORAL ->
      if (darkTheme) CoralDark else CoralLight
    AppColorPalette.ROYAL_INDIGO ->
      if (darkTheme) IndigoDark else IndigoLight
    AppColorPalette.BERRY_PLUM ->
      if (darkTheme) BerryDark else BerryLight
  }
}

// ── 1. Ocean Blue (Crisp Cobalt + Mint + Coral) ───────────────────────────────
private val OceanLight = lightColorScheme(
  primary = Color(0xFF1A6CE0),
  onPrimary = Color(0xFFFFFFFF),
  primaryContainer = Color(0xFFD6E6FF),
  onPrimaryContainer = Color(0xFF072C66),
  secondary = Color(0xFF0C7C59),
  onSecondary = Color(0xFFFFFFFF),
  secondaryContainer = Color(0xFFC7F4E2),
  onSecondaryContainer = Color(0xFF00281B),
  tertiary = Color(0xFFD44A2F),
  onTertiary = Color(0xFFFFFFFF),
  tertiaryContainer = Color(0xFFFFDBD4),
  onTertiaryContainer = Color(0xFF470C02),
  background = Color(0xFFF6F9FD),
  onBackground = Color(0xFF14181F),
  surface = Color(0xFFF6F9FD),
  onSurface = Color(0xFF14181F),
  surfaceVariant = Color(0xFFE1E8F2),
  onSurfaceVariant = Color(0xFF444D5C),
  surfaceContainerLowest = Color(0xFFFFFFFF),
  surfaceContainerLow = Color(0xFFEDF3FA),
  surfaceContainer = Color(0xFFE6EEF8),
  surfaceContainerHigh = Color(0xFFDDE7F4),
  surfaceContainerHighest = Color(0xFFD4E0F0),
  outline = Color(0xFF727C8C),
  outlineVariant = Color(0xFFC5CFDE),
  error = Color(0xFFC62828),
  onError = Color(0xFFFFFFFF),
  errorContainer = Color(0xFFFFDAD6),
  onErrorContainer = Color(0xFF410002),
)

private val OceanDark = darkColorScheme(
  primary = Color(0xFF7BB3FF),
  onPrimary = Color(0xFF002A66),
  primaryContainer = Color(0xFF13448F),
  onPrimaryContainer = Color(0xFFD6E6FF),
  secondary = Color(0xFF66DFB5),
  onSecondary = Color(0xFF003827),
  secondaryContainer = Color(0xFF0B563F),
  onSecondaryContainer = Color(0xFFC7F4E2),
  tertiary = Color(0xFFFF9A85),
  onTertiary = Color(0xFF561306),
  tertiaryContainer = Color(0xFF832715),
  onTertiaryContainer = Color(0xFFFFDBD4),
  background = Color(0xFF10141B),
  onBackground = Color(0xFFE3E8F0),
  surface = Color(0xFF10141B),
  onSurface = Color(0xFFE3E8F0),
  surfaceVariant = Color(0xFF39424F),
  onSurfaceVariant = Color(0xFFBDC6D4),
  surfaceContainerLowest = Color(0xFF0B0E14),
  surfaceContainerLow = Color(0xFF171C26),
  surfaceContainer = Color(0xFF1C2330),
  surfaceContainerHigh = Color(0xFF232B3A),
  surfaceContainerHighest = Color(0xFF2B3445),
  outline = Color(0xFF8690A0),
  outlineVariant = Color(0xFF39424F),
  error = Color(0xFFFF8A80),
  onError = Color(0xFF690005),
  errorContainer = Color(0xFF93000A),
  onErrorContainer = Color(0xFFFFDAD6),
)

// ── 2. Mint Leaf (Emerald + Sky Blue + Honey) ─────────────────────────────────
private val MintLight = lightColorScheme(
  primary = Color(0xFF0B8053),
  onPrimary = Color(0xFFFFFFFF),
  primaryContainer = Color(0xFFC4F5DD),
  onPrimaryContainer = Color(0xFF002919),
  secondary = Color(0xFF1A6CE0),
  onSecondary = Color(0xFFFFFFFF),
  secondaryContainer = Color(0xFFD6E6FF),
  onSecondaryContainer = Color(0xFF072C66),
  tertiary = Color(0xFFC76D00),
  onTertiary = Color(0xFFFFFFFF),
  tertiaryContainer = Color(0xFFFFE1BA),
  onTertiaryContainer = Color(0xFF3B1D00),
  background = Color(0xFFF5FBF8),
  onBackground = Color(0xFF131C18),
  surface = Color(0xFFF5FBF8),
  onSurface = Color(0xFF131C18),
  surfaceVariant = Color(0xFFDFECE5),
  onSurfaceVariant = Color(0xFF42514A),
  surfaceContainerLowest = Color(0xFFFFFFFF),
  surfaceContainerLow = Color(0xFFECF6F1),
  surfaceContainer = Color(0xFFE4F0EA),
  surfaceContainerHigh = Color(0xFFDCEAE2),
  surfaceContainerHighest = Color(0xFFD3E4DB),
  outline = Color(0xFF6F7F77),
  outlineVariant = Color(0xFFC1D0C8),
  error = Color(0xFFC62828),
  onError = Color(0xFFFFFFFF),
  errorContainer = Color(0xFFFFDAD6),
  onErrorContainer = Color(0xFF410002),
)

private val MintDark = darkColorScheme(
  primary = Color(0xFF63DFAA),
  onPrimary = Color(0xFF003822),
  primaryContainer = Color(0xFF0C5B3D),
  onPrimaryContainer = Color(0xFFC4F5DD),
  secondary = Color(0xFF7BB3FF),
  onSecondary = Color(0xFF002A66),
  secondaryContainer = Color(0xFF13448F),
  onSecondaryContainer = Color(0xFFD6E6FF),
  tertiary = Color(0xFFFFC16B),
  onTertiary = Color(0xFF472500),
  tertiaryContainer = Color(0xFF6E3D00),
  onTertiaryContainer = Color(0xFFFFE1BA),
  background = Color(0xFF0F1613),
  onBackground = Color(0xFFE0EBE5),
  surface = Color(0xFF0F1613),
  onSurface = Color(0xFFE0EBE5),
  surfaceVariant = Color(0xFF38463F),
  onSurfaceVariant = Color(0xFFBCCAC3),
  surfaceContainerLowest = Color(0xFF0A0F0D),
  surfaceContainerLow = Color(0xFF16201C),
  surfaceContainer = Color(0xFF1B2722),
  surfaceContainerHigh = Color(0xFF22302A),
  surfaceContainerHighest = Color(0xFF2A3A33),
  outline = Color(0xFF84938C),
  outlineVariant = Color(0xFF38463F),
  error = Color(0xFFFF8A80),
  onError = Color(0xFF690005),
  errorContainer = Color(0xFF93000A),
  onErrorContainer = Color(0xFFFFDAD6),
)

// ── 3. Warm Coral (Tangerine Coral + Teal + Amber) ────────────────────────────
private val CoralLight = lightColorScheme(
  primary = Color(0xFFD6452B),
  onPrimary = Color(0xFFFFFFFF),
  primaryContainer = Color(0xFFFFDAD2),
  onPrimaryContainer = Color(0xFF4A0F05),
  secondary = Color(0xFF007680),
  onSecondary = Color(0xFFFFFFFF),
  secondaryContainer = Color(0xFFC2F0F4),
  onSecondaryContainer = Color(0xFF00282C),
  tertiary = Color(0xFFB87000),
  onTertiary = Color(0xFFFFFFFF),
  tertiaryContainer = Color(0xFFFFE2B8),
  onTertiaryContainer = Color(0xFF391E00),
  background = Color(0xFFFFF8F6),
  onBackground = Color(0xFF211816),
  surface = Color(0xFFFFF8F6),
  onSurface = Color(0xFF211816),
  surfaceVariant = Color(0xFFF3E4E0),
  onSurfaceVariant = Color(0xFF564542),
  surfaceContainerLowest = Color(0xFFFFFFFF),
  surfaceContainerLow = Color(0xFFFAF0ED),
  surfaceContainer = Color(0xFFF5E8E4),
  surfaceContainerHigh = Color(0xFFEFE0DC),
  surfaceContainerHighest = Color(0xFFE9D8D3),
  outline = Color(0xFF887570),
  outlineVariant = Color(0xFFD8C6C1),
  error = Color(0xFFBA1A1A),
  onError = Color(0xFFFFFFFF),
  errorContainer = Color(0xFFFFDAD6),
  onErrorContainer = Color(0xFF410002),
)

private val CoralDark = darkColorScheme(
  primary = Color(0xFFFF9B87),
  onPrimary = Color(0xFF5C1507),
  primaryContainer = Color(0xFF8F2A18),
  onPrimaryContainer = Color(0xFFFFDAD2),
  secondary = Color(0xFF63D9E4),
  onSecondary = Color(0xFF00373C),
  secondaryContainer = Color(0xFF00535A),
  onSecondaryContainer = Color(0xFFC2F0F4),
  tertiary = Color(0xFFFFC26B),
  onTertiary = Color(0xFF452400),
  tertiaryContainer = Color(0xFF6A3A00),
  onTertiaryContainer = Color(0xFFFFE2B8),
  background = Color(0xFF181211),
  onBackground = Color(0xFFEEE0DD),
  surface = Color(0xFF181211),
  onSurface = Color(0xFFEEE0DD),
  surfaceVariant = Color(0xFF4B3D3A),
  onSurfaceVariant = Color(0xFFD0BFBB),
  surfaceContainerLowest = Color(0xFF120D0C),
  surfaceContainerLow = Color(0xFF211918),
  surfaceContainer = Color(0xFF281E1D),
  surfaceContainerHigh = Color(0xFF322625),
  surfaceContainerHighest = Color(0xFF3C2E2C),
  outline = Color(0xFF988682),
  outlineVariant = Color(0xFF4B3D3A),
  error = Color(0xFFFF8A80),
  onError = Color(0xFF690005),
  errorContainer = Color(0xFF93000A),
  onErrorContainer = Color(0xFFFFDAD6),
)

// ── 4. Studio Indigo (Crisp Indigo + Mint + Crimson) ──────────────────────────
private val IndigoLight = lightColorScheme(
  primary = Color(0xFF3949AB),
  onPrimary = Color(0xFFFFFFFF),
  primaryContainer = Color(0xFFDEE2FF),
  onPrimaryContainer = Color(0xFF0B1659),
  secondary = Color(0xFF007D63),
  onSecondary = Color(0xFFFFFFFF),
  secondaryContainer = Color(0xFFBDF5E4),
  onSecondaryContainer = Color(0xFF00281E),
  tertiary = Color(0xFFC93A52),
  onTertiary = Color(0xFFFFFFFF),
  tertiaryContainer = Color(0xFFFFD9DF),
  onTertiaryContainer = Color(0xFF440715),
  background = Color(0xFFF7F8FC),
  onBackground = Color(0xFF171822),
  surface = Color(0xFFF7F8FC),
  onSurface = Color(0xFF171822),
  surfaceVariant = Color(0xFFE3E5F2),
  onSurfaceVariant = Color(0xFF47495A),
  surfaceContainerLowest = Color(0xFFFFFFFF),
  surfaceContainerLow = Color(0xFFEEF0F9),
  surfaceContainer = Color(0xFFE7EAF6),
  surfaceContainerHigh = Color(0xFFDFE3F1),
  surfaceContainerHighest = Color(0xFFD7DBEC),
  outline = Color(0xFF75788A),
  outlineVariant = Color(0xFFC6C9D9),
  error = Color(0xFFC62828),
  onError = Color(0xFFFFFFFF),
  errorContainer = Color(0xFFFFDAD6),
  onErrorContainer = Color(0xFF410002),
)

private val IndigoDark = darkColorScheme(
  primary = Color(0xFFA2AEFF),
  onPrimary = Color(0xFF121F6F),
  primaryContainer = Color(0xFF28358C),
  onPrimaryContainer = Color(0xFFDEE2FF),
  secondary = Color(0xFF66DFC2),
  onSecondary = Color(0xFF00382B),
  secondaryContainer = Color(0xFF005543),
  onSecondaryContainer = Color(0xFFBDF5E4),
  tertiary = Color(0xFFFF96A6),
  onTertiary = Color(0xFF540D1B),
  tertiaryContainer = Color(0xFF832032),
  onTertiaryContainer = Color(0xFFFFD9DF),
  background = Color(0xFF11121A),
  onBackground = Color(0xFFE3E5F0),
  surface = Color(0xFF11121A),
  onSurface = Color(0xFFE3E5F0),
  surfaceVariant = Color(0xFF3B3D4D),
  onSurfaceVariant = Color(0xFFBFC2D4),
  surfaceContainerLowest = Color(0xFF0C0D14),
  surfaceContainerLow = Color(0xFF191B26),
  surfaceContainer = Color(0xFF1E2130),
  surfaceContainerHigh = Color(0xFF262A3B),
  surfaceContainerHighest = Color(0xFF2F3347),
  outline = Color(0xFF888B9D),
  outlineVariant = Color(0xFF3B3D4D),
  error = Color(0xFFFF8A80),
  onError = Color(0xFF690005),
  errorContainer = Color(0xFF93000A),
  onErrorContainer = Color(0xFFFFDAD6),
)

// ── 5. Rose Berry (Vibrant Berry + Teal + Saffron) ────────────────────────────
private val BerryLight = lightColorScheme(
  primary = Color(0xFFC4255B),
  onPrimary = Color(0xFFFFFFFF),
  primaryContainer = Color(0xFFFFD9E2),
  onPrimaryContainer = Color(0xFF47031C),
  secondary = Color(0xFF00796B),
  onSecondary = Color(0xFFFFFFFF),
  secondaryContainer = Color(0xFFBEF3EB),
  onSecondaryContainer = Color(0xFF002722),
  tertiary = Color(0xFFB96800),
  onTertiary = Color(0xFFFFFFFF),
  tertiaryContainer = Color(0xFFFFE1B9),
  onTertiaryContainer = Color(0xFF391D00),
  background = Color(0xFFFFF7F9),
  onBackground = Color(0xFF21171B),
  surface = Color(0xFFFFF7F9),
  onSurface = Color(0xFF21171B),
  surfaceVariant = Color(0xFFF3E2E7),
  onSurfaceVariant = Color(0xFF564349),
  surfaceContainerLowest = Color(0xFFFFFFFF),
  surfaceContainerLow = Color(0xFFFAEDF1),
  surfaceContainer = Color(0xFFF5E5EA),
  surfaceContainerHigh = Color(0xFFEFDDE2),
  surfaceContainerHighest = Color(0xFFE9D5DC),
  outline = Color(0xFF887279),
  outlineVariant = Color(0xFFD8C2C9),
  error = Color(0xFFBA1A1A),
  onError = Color(0xFFFFFFFF),
  errorContainer = Color(0xFFFFDAD6),
  onErrorContainer = Color(0xFF410002),
)

private val BerryDark = darkColorScheme(
  primary = Color(0xFFFF8FB2),
  onPrimary = Color(0xFF5C0725),
  primaryContainer = Color(0xFF8F1842),
  onPrimaryContainer = Color(0xFFFFD9E2),
  secondary = Color(0xFF66DFD0),
  onSecondary = Color(0xFF003730),
  secondaryContainer = Color(0xFF00534A),
  onSecondaryContainer = Color(0xFFBEF3EB),
  tertiary = Color(0xFFFFC168),
  onTertiary = Color(0xFF452300),
  tertiaryContainer = Color(0xFF6B3900),
  onTertiaryContainer = Color(0xFFFFE1B9),
  background = Color(0xFF171114),
  onBackground = Color(0xFFEEE0E4),
  surface = Color(0xFF171114),
  onSurface = Color(0xFFEEE0E4),
  surfaceVariant = Color(0xFF4A3B40),
  onSurfaceVariant = Color(0xFFD0BEC4),
  surfaceContainerLowest = Color(0xFF110C0E),
  surfaceContainerLow = Color(0xFF21181C),
  surfaceContainer = Color(0xFF271D22),
  surfaceContainerHigh = Color(0xFF31252B),
  surfaceContainerHighest = Color(0xFF3C2D34),
  outline = Color(0xFF98848B),
  outlineVariant = Color(0xFF4A3B40),
  error = Color(0xFFFF8A80),
  onError = Color(0xFF690005),
  errorContainer = Color(0xFF93000A),
  onErrorContainer = Color(0xFFFFDAD6),
)

// ── Semantic Price Status Roles ───────────────────────────────────────────────
@Immutable
data class PriceSemanticColors(
  val isDark: Boolean,
  val drop: Color,
  val onDropContainer: Color,
  val dropContainer: Color,
  val rise: Color,
  val onRiseContainer: Color,
  val riseContainer: Color,
  val target: Color,
  val onTargetContainer: Color,
  val targetContainer: Color,
)

val LightPriceSemanticColors = PriceSemanticColors(
  isDark = false,
  drop = Color(0xFF0A7B4F),
  onDropContainer = Color(0xFF003822),
  dropContainer = Color(0xFFC2F3DD),
  rise = Color(0xFFC62828),
  onRiseContainer = Color(0xFF4E0808),
  riseContainer = Color(0xFFFFD8D6),
  target = Color(0xFFB46000),
  onTargetContainer = Color(0xFF3B1D00),
  targetContainer = Color(0xFFFFE4B5),
)

val DarkPriceSemanticColors = PriceSemanticColors(
  isDark = true,
  drop = Color(0xFF66DFAA),
  onDropContainer = Color(0xFFC2F3DD),
  dropContainer = Color(0xFF0E4730),
  rise = Color(0xFFFF8A80),
  onRiseContainer = Color(0xFFFFDAD6),
  riseContainer = Color(0xFF5D1318),
  target = Color(0xFFFFC766),
  onTargetContainer = Color(0xFFFFE7B8),
  targetContainer = Color(0xFF4B2E00),
)

fun Color.adaptiveForTheme(isDark: Boolean): Color {
  val lum = this.luminance()
  return when {
    isDark && lum < 0.16f  -> lerp(this, Color.White, 0.46f)
    !isDark && lum > 0.45f -> lerp(this, Color.Black, 0.25f)
    else -> this
  }
}
