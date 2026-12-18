package com.workflow.ops.core.designsystem

import androidx.compose.ui.graphics.Color

/**
 * Final brand tokens extracted from the official SAPUTRA GROUP logo (SG).
 * Source dominant colors:
 * - Crimson Red: #E80102 (UI tuned #C80405 for crisp contrast on white)
 * - Jet Black:   #010101 (UI tuned #111315 for eye comfort on light/dark surfaces)
 */
object BrandTokens {
    const val TempBrandName = "SAPUTRA GROUP"
    const val TempBrandSubtitle = "Workforce & Operations Management"

    // Exact extracted logo colors
    val LogoRed = Color(0xFFE80102)
    val LogoBlack = Color(0xFF010101)

    // Light palette — crisp white + obsidian black + crimson red accent
    val PrimaryLight = Color(0xFF111315)
    val OnPrimaryLight = Color(0xFFFFFFFF)
    val PrimaryContainerLight = Color(0xFFE5E7EB)
    val OnPrimaryContainerLight = Color(0xFF0B0D0F)

    val SecondaryLight = Color(0xFFC80405)
    val OnSecondaryLight = Color(0xFFFFFFFF)
    val SecondaryContainerLight = Color(0xFFFEE2E2)
    val OnSecondaryContainerLight = Color(0xFF7F0606)

    val BackgroundLight = Color(0xFFF6F7F9)
    val SurfaceLight = Color(0xFFFFFFFF)
    val SurfaceVariantLight = Color(0xFFECEEF2)
    val OutlineLight = Color(0xFFD1D5DB)
    val OnBackgroundLight = Color(0xFF111315)
    val OnSurfaceLight = Color(0xFF111315)
    val OnSurfaceVariantLight = Color(0xFF4B5563)

    // Dark palette — deep obsidian + refined crimson highlight
    val PrimaryDark = Color(0xFFF3F4F6)
    val OnPrimaryDark = Color(0xFF111315)
    val PrimaryContainerDark = Color(0xFF27272A)
    val OnPrimaryContainerDark = Color(0xFFF9FAFB)

    val SecondaryDark = Color(0xFFFF4D4F)
    val OnSecondaryDark = Color(0xFF2B0202)
    val SecondaryContainerDark = Color(0xFF5C0A0A)
    val OnSecondaryContainerDark = Color(0xFFFECACA)

    val BackgroundDark = Color(0xFF0B0C0E)
    val SurfaceDark = Color(0xFF141619)
    val SurfaceVariantDark = Color(0xFF1F2227)
    val OutlineDark = Color(0xFF32363E)
    val OnBackgroundDark = Color(0xFFF3F4F6)
    val OnSurfaceDark = Color(0xFFF3F4F6)
    val OnSurfaceVariantDark = Color(0xFF9CA3AF)

    // Semantic status colors
    val StatusSuccess = Color(0xFF15803D)
    val StatusSuccessBg = Color(0xFFDCFCE7)
    val StatusWarning = Color(0xFFD97706)
    val StatusWarningBg = Color(0xFFFEF3C7)
    val StatusDanger = Color(0xFFC80405)
    val StatusDangerBg = Color(0xFFFEE2E2)
    val StatusInfo = Color(0xFF1D4ED8)
    val StatusInfoBg = Color(0xFFDBEAFE)
}
