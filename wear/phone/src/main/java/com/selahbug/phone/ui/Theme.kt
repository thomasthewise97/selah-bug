package com.selahbug.phone.ui

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val Rose = Color(0xFFC08B92)
val RoseDark = Color(0xFF9B646D)
val RoseMid = Color(0xFFB47B84)
val RoseDeep = Color(0xFF8D5760)
val Accent = Color(0xFFA86F78)
val Bg = Color(0xFFF8F5F2)
val TextMain = Color(0xFF2C3E50)
val Muted = Color(0xFF7F8C8D)

val DarkBg = Color(0xFF161214)
val DarkCard = Color(0xFF241C1F)
val DarkText = Color(0xFFF6EEF0)
val DarkMuted = Color(0xFFCBB8BC)
val LightSuggestion = Color(0xFFFFF8E7)
val DarkSuggestion = Color(0xFF3A2C22)
val LightSuggestionTitle = Color(0xFFD35400)
val DarkSuggestionTitle = Color(0xFFF0B27A)

private val LightScheme = lightColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    secondary = RoseDark,
    background = Bg,
    surface = Color.White,
    onBackground = TextMain,
    onSurface = TextMain
)

private val DarkScheme = darkColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    secondary = RoseDark,
    background = DarkBg,
    surface = DarkCard,
    onBackground = DarkText,
    onSurface = DarkText
)

@Composable
fun SelahPhoneTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    val scheme = if (darkTheme) DarkScheme else LightScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = RoseDark.toArgb()
            window.navigationBarColor = scheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
        }
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
fun selahMuted(): Color = if (MaterialTheme.colorScheme.background == DarkBg) DarkMuted else Muted

@Composable
fun selahSuggestionBg(): Color =
    if (MaterialTheme.colorScheme.background == DarkBg) DarkSuggestion else LightSuggestion

@Composable
fun selahSuggestionTitle(): Color =
    if (MaterialTheme.colorScheme.background == DarkBg) DarkSuggestionTitle else LightSuggestionTitle
