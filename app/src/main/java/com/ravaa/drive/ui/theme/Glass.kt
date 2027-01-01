package com.ravaa.drive.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Mac-style frosted glass card, sadar tema: di dark memakai kilap putih
 * translusen, di light permukaan putih dengan border outlineVariant.
 * Harus dipanggil dari composable (membaca colorScheme saat ini).
 */
@Composable
fun Modifier.glassCard(corner: Dp = 20.dp): Modifier {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val fill = if (dark) {
        Brush.linearGradient(listOf(Color.White.copy(0.10f), Color.White.copy(0.04f)))
    } else {
        Brush.linearGradient(listOf(Color.White.copy(0.85f), Color.White.copy(0.55f)))
    }
    val stroke = if (dark) Color.White.copy(0.12f) else scheme.outlineVariant.copy(alpha = 0.8f)
    return this
        .clip(RoundedCornerShape(corner))
        .background(fill)
        .border(1.dp, stroke, RoundedCornerShape(corner))
}

/**
 * Base sesuai tema + glow lembut. Menyediakan LocalContentColor yang
 * kontras dengan base (putih di dark, onSurface di light) — Box telanjang
 * tidak memberi warna konten (default hitam), jadi semua Text/Icon tanpa
 * warna eksplisit tetap terbaca di kedua tema.
 */
@Composable
fun GlassBackground(content: @Composable BoxScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    CompositionLocalProvider(LocalContentColor provides scheme.onSurface) {
        Box(Modifier.fillMaxSize().background(scheme.background)) {
            // Kotak glow raksasa (1400dp) tanpa radius eksplisit: gradien
            // radial selalu habis ke transparan di dalam kotak di semua
            // densitas, jadi tidak ada tepi lurus kotak yang terlihat.
            Box(
                Modifier
                    .size(1400.dp)
                    .offset((-700).dp, (-700).dp)
                    .background(
                        Brush.radialGradient(
                            listOf(Color(0xFF3B82F6).copy(if (dark) 0.32f else 0.14f), Color.Transparent)
                        )
                    )
            )
            Box(
                Modifier
                    .size(1400.dp)
                    .offset((-370).dp, (-60).dp)
                    .background(
                        Brush.radialGradient(
                            listOf(Color(0xFF8B5CF6).copy(if (dark) 0.22f else 0.10f), Color.Transparent)
                        )
                    )
            )
            content()
        }
    }
}
