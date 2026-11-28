package com.pricedrop.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.pricedrop.app.data.model.AppColorPalette
import com.pricedrop.app.data.model.AppThemeMode

/** M3E 8-step Shape Scale. */
val PriceDropShapes = Shapes(
  extraSmall = RoundedCornerShape(4.dp),
  small = RoundedCornerShape(8.dp),
  medium = RoundedCornerShape(12.dp),
  large = RoundedCornerShape(16.dp),
  extraLarge = RoundedCornerShape(28.dp),
  largeIncreased = RoundedCornerShape(22.dp),
  extraLargeIncreased = RoundedCornerShape(32.dp),
  extraExtraLarge = RoundedCornerShape(44.dp),
)

val LocalPriceSemanticColors = staticCompositionLocalOf { LightPriceSemanticColors }

val PriceColor: PriceSemanticColors
  @Composable
  @ReadOnlyComposable
  get() = LocalPriceSemanticColors.current

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PriceDropTheme(
  themeMode: AppThemeMode = AppThemeMode.SYSTEM,
  colorPalette: AppColorPalette = AppColorPalette.OCEAN_BLUE,
  content: @Composable () -> Unit,
) {
  val context = LocalContext.current
  val darkTheme = when (themeMode) {
    AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    AppThemeMode.LIGHT  -> false
    AppThemeMode.DARK   -> true
  }

  val colorScheme = if (
    colorPalette == AppColorPalette.DYNAMIC_WALLPAPER &&
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
  ) {
    if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
  } else {
    schemeForPalette(colorPalette, darkTheme)
  }

  val semanticColors = if (darkTheme) DarkPriceSemanticColors else LightPriceSemanticColors

  CompositionLocalProvider(LocalPriceSemanticColors provides semanticColors) {
    MaterialExpressiveTheme(
      colorScheme = colorScheme,
      motionScheme = MotionScheme.expressive(),
      shapes = PriceDropShapes,
      typography = Typography,
      content = content,
    )
  }
}
