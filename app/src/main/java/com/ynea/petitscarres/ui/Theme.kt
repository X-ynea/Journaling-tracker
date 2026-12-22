@file:OptIn(ExperimentalTextApi::class)

package com.ynea.petitscarres.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ynea.petitscarres.R
import com.ynea.petitscarres.render.INK

val Desk = Color(0xFF5E7F7C)
val Paper = Color(0xFFFBF6EC)
val PaperShade = Color(0xFFF1E8D8)
val Ink = Color(INK)
val InkSoft = Color(0xFF7A6A68)
val Berry = Color(0xFFA83F61)

private fun weight(value: Int) =
    Font(R.font.jakarta, FontWeight(value), variationSettings = FontVariation.Settings(FontVariation.weight(value)))

private val Jakarta = FontFamily(weight(400), weight(600), weight(700))

private fun text(size: Int, weight: Int = 400) = TextStyle(
    fontFamily = Jakarta, fontWeight = FontWeight(weight), fontSize = size.sp, lineHeight = (size * 1.35f).sp,
)

@Composable
fun JournalTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = lightColorScheme(
        primary = Berry, onPrimary = Paper,
        secondaryContainer = PaperShade, onSecondaryContainer = Ink,
        background = Paper, onBackground = Ink,
        surface = Paper, onSurface = Ink,
        surfaceVariant = PaperShade, onSurfaceVariant = InkSoft,
        surfaceContainerLow = Paper, surfaceContainer = Paper, surfaceContainerHigh = Paper,
        surfaceContainerHighest = PaperShade,
        outline = InkSoft, outlineVariant = Color(0xFFDACDBB),
        error = Color(0xFFB3382C),
    ),
    typography = Typography(
        headlineLarge = text(26, 700), headlineMedium = text(22, 700), headlineSmall = text(18, 700),
        titleLarge = text(20, 700), titleMedium = text(16, 600),
        bodyLarge = text(16), bodyMedium = text(14), bodySmall = text(12),
        labelLarge = text(15, 600), labelMedium = text(13), labelSmall = text(11),
    ),
    content = content,
)

@Composable
fun InkButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) =
    Button(
        onClick, modifier, enabled,
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp),
    ) { Text(text) }
