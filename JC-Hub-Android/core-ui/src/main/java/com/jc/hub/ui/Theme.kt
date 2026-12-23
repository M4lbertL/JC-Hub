package com.jc.hub.ui
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
val JCBlue=Color(0xFF49A4FF)
@Composable fun JCTheme(content: @Composable ()->Unit) {
    MaterialTheme(colorScheme=darkColorScheme(
        primary=JCBlue,background=Color(0xFF09121E),surface=Color(0xFF101D2D),
        secondary=Color(0xFF73DFC8),secondaryContainer=Color(0xFF174870),onSecondaryContainer=Color(0xFFB9E9FF),surfaceVariant=Color(0xFF23374F)),content=content)
}
