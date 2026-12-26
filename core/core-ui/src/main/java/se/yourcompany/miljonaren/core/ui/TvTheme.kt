package se.yourcompany.miljonaren.core.ui

import androidx.compose.ui.graphics.Color

object TvTheme {
    val Background = Color(0xFF0B1020)
    val Surface = Color(0xFF151D33)
    val SurfaceAlt = Color(0xFF1B2540)
    val Accent = Color(0xFFD4AF37)
    val TextPrimary = Color(0xFFF5F7FF)
    val TextSecondary = Color(0xFFB8C0D9)
    val Success = Color(0xFF4CAF50)
    val Error = Color(0xFFFF6B6B)

    private val PlayerColors = listOf(
        Color(0xFFD4AF37),
        Color(0xFF4FC3F7),
        Color(0xFFF08BC0),
        Color(0xFF8BC34A)
    )

    fun playerColor(index: Int): Color =
        PlayerColors[((index % PlayerColors.size) + PlayerColors.size) % PlayerColors.size]
}
