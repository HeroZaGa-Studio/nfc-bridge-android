package com.nfcbridge.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.nfcbridge.ui.R
import com.nfcbridge.ui.theme.NfcTheme

/**
 * Icono de Configuración estilo Material Symbols que incorpora una flecha hacia abajo
 * en la esquina inferior derecha cuando existe una actualización disponible.
 */
@Composable
fun SettingsUpdateIcon(
    hasUpdate: Boolean,
    contentDescription: String?,
    tint: Color = NfcTheme.colors.textMuted,
    badgeColor: Color = NfcTheme.colors.accentContent,
    cutoutColor: Color = NfcTheme.colors.canvasDark,
    modifier: Modifier = Modifier.size(24.dp)
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_symbols_settings),
            contentDescription = contentDescription,
            tint = if (hasUpdate) NfcTheme.colors.textPrimary else tint,
            modifier = Modifier.fillMaxSize()
        )
        if (hasUpdate) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val cx = w * 0.77f
                val cy = h * 0.76f
                val cutoutRadius = w * 0.25f

                // Fondo recortado alrededor de la flecha (mismo patrón visual modular que settings_b_roll)
                drawCircle(
                    color = cutoutColor,
                    radius = cutoutRadius,
                    center = Offset(cx, cy)
                )

                val topY = cy - w * 0.14f
                val tipY = cy + w * 0.14f
                val headW = w * 0.12f
                val headMidY = cy + w * 0.02f

                val arrowPath = Path().apply {
                    moveTo(cx, topY)
                    lineTo(cx, tipY)
                    moveTo(cx - headW, headMidY)
                    lineTo(cx, tipY)
                    lineTo(cx + headW, headMidY)
                }
                drawPath(
                    path = arrowPath,
                    color = badgeColor,
                    style = Stroke(
                        width = w * 0.095f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }
    }
}
