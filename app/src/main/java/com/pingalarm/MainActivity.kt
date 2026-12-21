package com.pingalarm
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.pingalarm.ui.PingApp
private val NightScheme = darkColorScheme(
    primary = Color(0xFF79E2CB), onPrimary = Color(0xFF06251F),
    secondary = Color(0xFFFFC96B), onSecondary = Color(0xFF332100),
    tertiary = Color(0xFFA8B9FF), background = Color(0xFF09111F),
    onBackground = Color(0xFFEAF1FF), surface = Color(0xFF111D2E),
    onSurface = Color(0xFFEAF1FF), surfaceVariant = Color(0xFF1B2A40),
    onSurfaceVariant = Color(0xFFB8C6D9), outline = Color(0xFF46566D),
)
private val DayScheme = lightColorScheme(
    primary = Color(0xFF006B5A), onPrimary = Color.White,
    secondary = Color(0xFF8A5A00), tertiary = Color(0xFF4259A8),
    background = Color(0xFFF4F7FA), surface = Color.White,
    surfaceVariant = Color(0xFFE8EEF3),
)
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) NightScheme else DayScheme) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { PingApp() }
            }
        }
    }
}
