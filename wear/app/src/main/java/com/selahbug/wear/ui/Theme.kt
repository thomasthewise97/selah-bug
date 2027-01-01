package com.selahbug.wear.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material.Colors
import androidx.wear.compose.material.MaterialTheme

val Rose = Color(0xFFC08B92)
val RoseDark = Color(0xFF9B646D)
val RoseMid = Color(0xFFB47B84)
val RoseDeep = Color(0xFF8D5760)
val WearBg = Color(0xFF140F10)

private val SelahColors = Colors(
    primary = Rose,
    primaryVariant = RoseDeep,
    secondary = RoseMid,
    secondaryVariant = RoseDark,
    background = WearBg,
    surface = Color(0xFF24181B),
    error = Color(0xFFE57373),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Color(0xFFF8F1F2),
    onSurface = Color(0xFFF8F1F2),
    onError = Color.Black
)

@Composable
fun SelahWearTheme(content: @Composable () -> Unit) {
    MaterialTheme(colors = SelahColors, content = content)
}
