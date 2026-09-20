package com.example.ui.theme

import androidx.compose.ui.graphics.Color

object CyberTheme {
    val AppBackground = Color(0xFF09090E)
    val CardBackground = Color(0xFF15151E)
    val CardHover = Color(0xFF1E1E28)
    val TextMain = Color(0xFFFFFFFF)
    val TextMuted = Color(0xFF8E8E9F)

    val AccentPink = Color(0xFFF91155)
    val AccentCyan = Color(0xFF00E5FF)
    val AccentGreen = Color(0xFF00FF66)
    val AccentPurple = Color(0xFFB200FF)
    val AccentOrange = Color(0xFFFF3D00)
    val AccentGold = Color(0xFFFFD700)

    // Official Wave Radio Gradient Language: Orange -> Pink -> Purple -> Blue
    val WaveOrange = Color(0xFFFF7A00)
    val WavePink = Color(0xFFFF2A85)
    val WavePurple = Color(0xFF8E24AA)
    val WaveBlue = Color(0xFF00E5FF)
    val WaveGradientColors = listOf(WaveOrange, WavePink, WavePurple, WaveBlue)

    fun getAccentColor(id: String): Color {
        return when (id.lowercase()) {
            "pink" -> AccentPink
            "cyan" -> AccentCyan
            "green" -> AccentGreen
            "purple" -> AccentPurple
            "orange" -> AccentOrange
            "gold" -> AccentGold
            else -> AccentPink
        }
    }

    fun getGlowColor(id: String): Color {
        return getAccentColor(id).copy(alpha = 0.4f)
    }

    // Colors for the 20 Premium Aura Glass modes (mapped from HTML)
    fun getGlassBackground(style: String): Color {
        return when (style.lowercase()) {
            "classic" -> Color(0x4D141419) // rgba(20, 20, 25, 0.3)
            "frosted" -> Color(0x1AFFFFFF) // rgba(255, 255, 255, 0.1)
            "neon" -> Color(0x660A050F)    // rgba(10, 5, 15, 0.4)
            "abyss" -> Color(0xCC000000)   // rgba(0, 0, 0, 0.8)
            "holo" -> Color(0x33321432)    // rgba(50, 20, 50, 0.2)
            "cyber" -> Color(0x66141400)   // rgba(20, 20, 0, 0.4)
            "ghost" -> Color(0x08FFFFFF)   // rgba(255, 255, 255, 0.03)
            "crimson" -> Color(0x6628000A) // rgba(40, 0, 10, 0.4)
            "matrix" -> Color(0x66001E0A)  // rgba(0, 30, 10, 0.4)
            "sapphire" -> Color(0x66000A28)// rgba(0, 10, 40, 0.4)
            "amethyst" -> Color(0x661E0028)// rgba(30, 0, 40, 0.4)
            "gold" -> Color(0x661E1400)    // rgba(30, 20, 0, 0.4)
            "obsidian" -> Color(0x99050505)// rgba(5, 5, 5, 0.6)
            "prism" -> Color(0x3314141E)   // rgba(20, 20, 30, 0.2)
            "retro" -> Color(0x6614001E)   // rgba(20, 0, 30, 0.4)
            "smoke" -> Color(0x33323232)   // rgba(50, 50, 50, 0.2)
            "liquid" -> Color(0x3300283C)  // rgba(0, 40, 60, 0.2)
            "mirage" -> Color(0x333C1400)  // rgba(60, 20, 0, 0.2)
            "void" -> Color(0x80000000)    // rgba(0, 0, 0, 0.5)
            "candy" -> Color(0x33280A1E)   // rgba(40, 10, 30, 0.2)
            else -> CardBackground
        }
    }

    fun getGlassBorderColor(style: String, accentId: String): Color {
        val accent = getAccentColor(accentId)
        return when (style.lowercase()) {
            "classic" -> Color(0x1AFFFFFF)
            "frosted" -> Color(0x4DFFFFFF)
            "neon" -> accent.copy(alpha = 0.6f)
            "abyss" -> Color(0x05FFFFFF)
            "holo" -> Color(0x6600E5FF)
            "cyber" -> Color(0xFF00E5FF)
            "ghost" -> Color(0x0DFFFFFF)
            "crimson" -> Color(0x66FF003C)
            "matrix" -> Color(0x6600FF66)
            "sapphire" -> Color(0x660055FF)
            "amethyst" -> Color(0x66B200FF)
            "gold" -> Color(0x66FFD700)
            "obsidian" -> Color(0x33FFFFFF)
            "prism" -> Color(0x1AFFFFFF)
            "retro" -> accent.copy(alpha = 0.5f)
            "smoke" -> Color(0x33969696)
            "liquid" -> Color(0x3300E5FF)
            "mirage" -> Color(0x33FF3D00)
            "void" -> Color.Transparent
            "candy" -> Color(0x66FF77AA)
            else -> Color(0x08FFFFFF)
        }
    }
}
