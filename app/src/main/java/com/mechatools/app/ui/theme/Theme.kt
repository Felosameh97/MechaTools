package com.mechatools.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val MechaDarkColorScheme = darkColorScheme(
    primary = MechaCyan,
    onPrimary = MechaBg,
    primaryContainer = MechaCyanDim,
    onPrimaryContainer = MechaTextPrimary,
    secondary = MechaAmber,
    onSecondary = MechaBg,
    tertiary = MechaEmerald,
    onTertiary = MechaBg,
    error = MechaRed,
    onError = MechaTextPrimary,
    background = MechaBg,
    onBackground = MechaTextPrimary,
    surface = MechaSurface,
    onSurface = MechaTextPrimary,
    surfaceVariant = MechaSurfaceElevated,
    onSurfaceVariant = MechaTextSecondary,
    outline = MechaBorder
)

@Composable
fun MechaToolsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MechaDarkColorScheme,
        typography = MechaTypography,
        content = content
    )
}
