package com.velokomp.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

data class VeloColors(
    val id: String,
    val name: String,
    val dark: Boolean,
    val bg: Color,
    val card: Color,
    val accent: Color,
    val onAccent: Color,
    val text: Color,
    val muted: Color,
    val stop: Color,
    val track: Color,
)

object VeloThemes {
    val all = listOf(
        VeloColors(
            "sand", "Песок", true,
            bg = Color(0xFF141210), card = Color(0xFF1F1C19), accent = Color(0xFFE3CBA0),
            onAccent = Color(0xFF3A2E1C), text = Color(0xFFF3EDE3), muted = Color(0xFF9A9186),
            stop = Color(0xFFD8643A), track = Color(0xFF2E2A25),
        ),
        VeloColors(
            "latte", "Латте", false,
            bg = Color(0xFFF4EDE1), card = Color(0xFFFFFAF2), accent = Color(0xFF8A6A3B),
            onAccent = Color(0xFFFFF8EC), text = Color(0xFF2A2219), muted = Color(0xFF85796A),
            stop = Color(0xFFC4502A), track = Color(0xFFE6DCCB),
        ),
        VeloColors(
            "lime", "Лайм", true,
            bg = Color(0xFF0B0B0B), card = Color(0xFF181818), accent = Color(0xFF97C459),
            onAccent = Color(0xFF173404), text = Color(0xFFF1EFE8), muted = Color(0xFF888780),
            stop = Color(0xFFD85A30), track = Color(0xFF2C2C2A),
        ),
        VeloColors(
            "ocean", "Океан", true,
            bg = Color(0xFF0C1417), card = Color(0xFF152025), accent = Color(0xFF7FD1C7),
            onAccent = Color(0xFF06302B), text = Color(0xFFEAF4F3), muted = Color(0xFF86A09D),
            stop = Color(0xFFE2725B), track = Color(0xFF22323A),
        ),
        VeloColors(
            "sunset", "Закат", true,
            bg = Color(0xFF17100E), card = Color(0xFF231915), accent = Color(0xFFFF9E6B),
            onAccent = Color(0xFF4A1B0C), text = Color(0xFFFBEDE6), muted = Color(0xFFA48C80),
            stop = Color(0xFFE24B4A), track = Color(0xFF35251F),
        ),
    )

    fun byId(id: String) = all.firstOrNull { it.id == id } ?: all.first()
}

val LocalVelo = staticCompositionLocalOf { VeloThemes.all.first() }

@Composable
fun VeloTheme(colors: VeloColors, content: @Composable () -> Unit) {
    val scheme = if (colors.dark) {
        darkColorScheme(
            primary = colors.accent, onPrimary = colors.onAccent, background = colors.bg,
            surface = colors.card, onBackground = colors.text, onSurface = colors.text,
        )
    } else {
        lightColorScheme(
            primary = colors.accent, onPrimary = colors.onAccent, background = colors.bg,
            surface = colors.card, onBackground = colors.text, onSurface = colors.text,
        )
    }
    CompositionLocalProvider(LocalVelo provides colors) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

fun Color.argb(): Int = toArgb()
