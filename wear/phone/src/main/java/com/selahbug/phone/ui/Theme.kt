package com.selahbug.phone.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Rose = Color(0xFFC08B92)
val RoseDark = Color(0xFF9B646D)
val RoseMid = Color(0xFFB47B84)
val RoseDeep = Color(0xFF8D5760)
val Accent = Color(0xFFA86F78)
val Bg = Color(0xFFF8F5F2)
val TextMain = Color(0xFF2C3E50)
val Muted = Color(0xFF7F8C8D)

private val Scheme = lightColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    secondary = RoseDark,
    background = Bg,
    surface = Color.White,
    onBackground = TextMain,
    onSurface = TextMain
)

@Composable
fun SelahPhoneTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, content = content)
}
