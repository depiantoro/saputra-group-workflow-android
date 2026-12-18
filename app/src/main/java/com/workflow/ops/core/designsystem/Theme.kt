package com.workflow.ops.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 4 dp spacing system per Blueprint v1.0.
 */
object WorkflowSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val xxxl = 32.dp
    val CardRadius = 16.dp
    val ButtonRadius = 12.dp
}

private val LightColors = lightColorScheme(
    primary = BrandTokens.PrimaryLight,
    onPrimary = BrandTokens.OnPrimaryLight,
    primaryContainer = BrandTokens.PrimaryContainerLight,
    onPrimaryContainer = BrandTokens.OnPrimaryContainerLight,
    secondary = BrandTokens.SecondaryLight,
    onSecondary = BrandTokens.OnSecondaryLight,
    secondaryContainer = BrandTokens.SecondaryContainerLight,
    onSecondaryContainer = BrandTokens.OnSecondaryContainerLight,
    background = BrandTokens.BackgroundLight,
    onBackground = BrandTokens.OnBackgroundLight,
    surface = BrandTokens.SurfaceLight,
    onSurface = BrandTokens.OnSurfaceLight,
    surfaceVariant = BrandTokens.SurfaceVariantLight,
    onSurfaceVariant = BrandTokens.OnSurfaceVariantLight,
    outline = BrandTokens.OutlineLight,
    error = BrandTokens.StatusDanger
)

private val DarkColors = darkColorScheme(
    primary = BrandTokens.PrimaryDark,
    onPrimary = BrandTokens.OnPrimaryDark,
    primaryContainer = BrandTokens.PrimaryContainerDark,
    onPrimaryContainer = BrandTokens.OnPrimaryContainerDark,
    secondary = BrandTokens.SecondaryDark,
    onSecondary = BrandTokens.OnSecondaryDark,
    secondaryContainer = BrandTokens.SecondaryContainerDark,
    onSecondaryContainer = BrandTokens.OnSecondaryContainerDark,
    background = BrandTokens.BackgroundDark,
    onBackground = BrandTokens.OnBackgroundDark,
    surface = BrandTokens.SurfaceDark,
    onSurface = BrandTokens.OnSurfaceDark,
    surfaceVariant = BrandTokens.SurfaceVariantDark,
    onSurfaceVariant = BrandTokens.OnSurfaceVariantDark,
    outline = BrandTokens.OutlineDark,
    error = BrandTokens.StatusDanger
)

private val WorkflowTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

private val WorkflowShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(WorkflowSpacing.ButtonRadius),
    large = RoundedCornerShape(WorkflowSpacing.CardRadius),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun WorkflowTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = WorkflowTypography,
        shapes = WorkflowShapes,
        content = content
    )
}
