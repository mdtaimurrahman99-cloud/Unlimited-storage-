package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Apple Liquid Glass Dark Palette (Deep Midnight + Translucent Frost + Ice Cyan)
val DarkBackground = Color(0xFF060A14)
val DarkSurface = Color(0xFF0E1629)
val DarkSurfaceVariant = Color(0xFF16213B)
val DarkSurfaceElevated = Color(0xFF1E2D4D)
val DarkOutline = Color(0xFF33476B)
val DarkOutlineSubtle = Color(0xFF202F4B)

val CyanPrimary = Color(0xFF5CE1FF)
val CyanOnPrimary = Color(0xFF032333)
val CyanContainer = Color(0xFF0F3E5E)
val CyanOnContainer = Color(0xFFD1F4FF)

val IndigoSecondary = Color(0xFF8B9DFF)
val IndigoOnSecondary = Color(0xFF10174A)
val IndigoContainer = Color(0xFF263070)
val IndigoOnContainer = Color(0xFFE5EAFF)

val EmeraldTertiary = Color(0xFF34D399)
val EmeraldOnTertiary = Color(0xFF052E1E)
val EmeraldContainer = Color(0xFF0D4633)
val EmeraldOnContainer = Color(0xFFA7F3D0)

val CoralError = Color(0xFFFF7A85)
val CoralContainer = Color(0xFF4F1B24)
val AmberWarning = Color(0xFFFBBF24)
val CloudflareOrange = Color(0xFFF6821F)
val CloudflareAmber = Color(0xFFFB923C)
val TelegramBlue = Color(0xFF2AABEE)

// Apple Liquid Glass Light Palette (Airy Pearl Frost + Apple Sky Blue + Specular White)
val LightBackground = Color(0xFFEAF2FC)
val LightSurface = Color(0xFFF7FAFF)
val LightSurfaceVariant = Color(0xFFE0ECFA)
val LightOutline = Color(0xFFC5D7EE)

val LightPrimary = Color(0xFF007AFF)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFD6EAFF)
val LightOnPrimaryContainer = Color(0xFF002B5C)

val LightSecondary = Color(0xFF5856D6)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFE4E3FF)
val LightOnSecondaryContainer = Color(0xFF1B1959)

val LightTertiary = Color(0xFF10B981)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFD1FAE5)
val LightOnTertiaryContainer = Color(0xFF064E3B)

val LightError = Color(0xFFDC2626)
val LightErrorContainer = Color(0xFFFEE2E2)

// Folder Accent Palette
enum class FolderColor(val key: String, val label: String, val color: Color) {
    CYAN("cyan", "Sky Cyan", Color(0xFF38BDF8)),
    INDIGO("indigo", "Indigo", Color(0xFF818CF8)),
    EMERALD("emerald", "Emerald", Color(0xFF34D399)),
    AMBER("amber", "Amber", Color(0xFFFBBF24)),
    ROSE("rose", "Rose", Color(0xFFFB7185)),
    VIOLET("violet", "Violet", Color(0xFFA78BFA)),
    TEAL("teal", "Teal", Color(0xFF2DD4BF)),
    SLATE("slate", "Slate", Color(0xFF94A3B8));

    companion object {
        fun fromKey(key: String?): FolderColor =
            entries.find { it.key == key } ?: CYAN
    }
}
