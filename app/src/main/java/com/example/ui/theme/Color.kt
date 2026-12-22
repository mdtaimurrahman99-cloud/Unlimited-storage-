package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Telefy Minimalist Monochrome Palette (inspired by clean frost-white cards + crisp charcoal accents)
val DarkBackground = Color(0xFF0E1116)
val DarkSurface = Color(0xFF171B22)
val DarkSurfaceVariant = Color(0xFF21262F)
val DarkSurfaceElevated = Color(0xFF2A313C)
val DarkOutline = Color(0xFF363E4A)
val DarkOutlineSubtle = Color(0xFF242A33)

val CyanPrimary = Color(0xFFF3F4F6)
val CyanOnPrimary = Color(0xFF11151C)
val CyanContainer = Color(0xFF242A34)
val CyanOnContainer = Color(0xFFF3F4F6)

val IndigoSecondary = Color(0xFFCBD2DC)
val IndigoOnSecondary = Color(0xFF11151C)
val IndigoContainer = Color(0xFF262C36)
val IndigoOnContainer = Color(0xFFE5E7EB)

val EmeraldTertiary = Color(0xFF34D399)
val EmeraldOnTertiary = Color(0xFF052E16)
val EmeraldContainer = Color(0xFF064E3B)
val EmeraldOnContainer = Color(0xFFD1FAE5)

val CoralError = Color(0xFFFCA5A5)
val CoralContainer = Color(0xFF450A0A)
val AmberWarning = Color(0xFFFBBF24)
val CloudflareOrange = Color(0xFFF6821F)
val CloudflareAmber = Color(0xFFFB923C)
val TelegramBlue = Color(0xFF2563EB)

// Semantic dot & chart accents (minimalist — used sparingly for status dots & storage bar)
val PhotosBlue = Color(0xFF2563EB)
val PhotosRed = Color(0xFFDC2626)
val PhotosYellow = Color(0xFFD97706)
val PhotosGreen = Color(0xFF16A34A)
val PhotosPurple = Color(0xFF4F46E5)
val TelefyBrown = Color(0xFF92400E)

// Telefy Hero Charcoal Surfaces
val TelefyInk = Color(0xFF14181F)
val TelefyCharcoalCard = Color(0xFF1E232A)
val TelefyCharcoalTrack = Color(0xFF3A414B)

// Telefy Light Frost Palette (matches reference screenshots!)
val LightFrostTop = Color(0xFFEBF0F4)
val LightFrostBottom = Color(0xFFDCE4EC)
val LightBackground = Color(0xFFE7EDF2)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFF3F5F8)
val LightOutline = Color(0xFFE3E8EE)
val LightDivider = Color(0xFFECEFF3)

// Telefy Paper Warm Minimal Palette (free default alongside Silver Glass)
val PaperTop = Color(0xFFF4F3EF)
val PaperBottom = Color(0xFFEAE8E2)
val PaperBackground = Color(0xFFEFEEEA)
val PaperSurface = Color(0xFFFFFFFF)
val PaperSurfaceVariant = Color(0xFFF2F1EC)
val PaperOutline = Color(0xFFE3E1DA)
val PaperDivider = Color(0xFFEBE9E3)
val WarmDisclaimerBg = Color(0xFFF6ECDD)
val WarmDisclaimerIcon = Color(0xFFB45309)

val LightPrimary = Color(0xFF14181F)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFF14181F)
val LightOnPrimaryContainer = Color(0xFFFFFFFF)

val LightSecondary = Color(0xFF5B6472)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFF1F4F8)
val LightOnSecondaryContainer = Color(0xFF14181F)

val LightTertiary = Color(0xFF15803D)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFDCFCE7)
val LightOnTertiaryContainer = Color(0xFF14532D)

val LightError = Color(0xFFB91C1C)
val LightErrorContainer = Color(0xFFFEE2E2)

// Album / Folder Accent Palette
enum class FolderColor(val key: String, val label: String, val color: Color) {
    CYAN("cyan", "Graphite", Color(0xFF1F242C)),
    INDIGO("indigo", "Indigo", Color(0xFF4F46E5)),
    EMERALD("emerald", "Green", Color(0xFF16A34A)),
    AMBER("amber", "Amber", Color(0xFFD97706)),
    ROSE("rose", "Rose", Color(0xFFDC2626)),
    VIOLET("violet", "Violet", Color(0xFF6D28D9)),
    TEAL("teal", "Teal", Color(0xFF0D9488)),
    SLATE("slate", "Slate", Color(0xFF475569));

    companion object {
        fun fromKey(key: String?): FolderColor =
            entries.find { it.key == key } ?: CYAN
    }
}
