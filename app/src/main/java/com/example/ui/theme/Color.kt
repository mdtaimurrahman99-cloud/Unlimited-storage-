package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Google Photos–inspired Material 3 Dark Palette (Obsidian Charcoal + Crisp Tonal Surfaces)
val DarkBackground = Color(0xFF131314)
val DarkSurface = Color(0xFF1E1F20)
val DarkSurfaceVariant = Color(0xFF282A2C)
val DarkSurfaceElevated = Color(0xFF333537)
val DarkOutline = Color(0xFF444746)
val DarkOutlineSubtle = Color(0xFF2F3133)

val CyanPrimary = Color(0xFFA8C7FA) // Google Material You Dark Blue
val CyanOnPrimary = Color(0xFF062E6F)
val CyanContainer = Color(0xFF004A77)
val CyanOnContainer = Color(0xFFC2E7FF)

val IndigoSecondary = Color(0xFFC2C9D6)
val IndigoOnSecondary = Color(0xFF1F2A38)
val IndigoContainer = Color(0xFF344054)
val IndigoOnContainer = Color(0xFFE3E8EF)

val EmeraldTertiary = Color(0xFF6DD58C) // Google Green (Dark)
val EmeraldOnTertiary = Color(0xFF0A3818)
val EmeraldContainer = Color(0xFF0F5223)
val EmeraldOnContainer = Color(0xFFC4EED0)

val CoralError = Color(0xFFF2B8B5)
val CoralContainer = Color(0xFF601410)
val AmberWarning = Color(0xFFFDD663)
val CloudflareOrange = Color(0xFFF6821F)
val CloudflareAmber = Color(0xFFFB923C)
val TelegramBlue = Color(0xFF2AABEE)

// Google Photos Iconic Quad Accents (used thoughtfully for badges, memories, and storage meter)
val PhotosBlue = Color(0xFF4285F4)
val PhotosRed = Color(0xFFEA4335)
val PhotosYellow = Color(0xFFFBBC04)
val PhotosGreen = Color(0xFF34A853)
val PhotosPurple = Color(0xFFA142F4)

// Google Photos–inspired Material 3 Light Palette (Pure Crisp White + Soft Tonal Blue-Gray)
val LightBackground = Color(0xFFFFFFFF)
val LightSurface = Color(0xFFF8FAFD)
val LightSurfaceVariant = Color(0xFFF0F4F9)
val LightOutline = Color(0xFFDDE3EA)

val LightPrimary = Color(0xFF0B57D0) // Google Material You Light Blue
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFC2E7FF)
val LightOnPrimaryContainer = Color(0xFF001D35)

val LightSecondary = Color(0xFF444746)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFE8EDF4)
val LightOnSecondaryContainer = Color(0xFF1F1F1F)

val LightTertiary = Color(0xFF146C2E)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFC4EED0)
val LightOnTertiaryContainer = Color(0xFF072711)

val LightError = Color(0xFFB3261E)
val LightErrorContainer = Color(0xFFF9DEDC)

// Album / Folder Accent Palette
enum class FolderColor(val key: String, val label: String, val color: Color) {
    CYAN("cyan", "Photos Blue", Color(0xFF4285F4)),
    INDIGO("indigo", "Indigo", Color(0xFF5C6BC0)),
    EMERALD("emerald", "Green", Color(0xFF34A853)),
    AMBER("amber", "Gold", Color(0xFFFBBC04)),
    ROSE("rose", "Coral", Color(0xFFEA4335)),
    VIOLET("violet", "Lavender", Color(0xFFA142F4)),
    TEAL("teal", "Teal", Color(0xFF009688)),
    SLATE("slate", "Slate", Color(0xFF607D8B));

    companion object {
        fun fromKey(key: String?): FolderColor =
            entries.find { it.key == key } ?: CYAN
    }
}
