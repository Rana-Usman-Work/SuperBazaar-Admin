package com.superbazaar.admin.ui.theme

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

@Composable
fun SuperBazaarAdminLogo(modifier: Modifier = Modifier, fontSize: TextUnit = 24.sp) {
    // The exact gradient from your Consumer app screenshot
    val logoGradient = Brush.horizontalGradient(
        colors = listOf(Color(0xFF1E88E5), Color(0xFFD32F2F), Color(0xFFFFA000))
    )

    Row(modifier = modifier) {
        Text(
            text = "SuperBazaar",
            fontSize = fontSize,
            fontWeight = FontWeight.ExtraBold,
            style = TextStyle(brush = logoGradient)
        )
        Text(
            text = " Admin",
            fontSize = fontSize,
            fontWeight = FontWeight.Light,
            color = VibrantPurple
        )
    }
}
