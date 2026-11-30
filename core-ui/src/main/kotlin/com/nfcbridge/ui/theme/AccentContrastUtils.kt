package com.nfcbridge.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Utilidades de contraste WCAG 2.1 y conversión RGB/HSL en Kotlin puro
 * para evitar colores de acento ilegibles (p. ej. blanco en tema claro o negro en tema oscuro).
 */
object AccentContrastUtils {

    fun relativeLuminance(color: Color): Float {
        fun linearize(c: Float): Float =
            if (c <= 0.03928f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)

        val r = linearize(color.red)
        val g = linearize(color.green)
        val b = linearize(color.blue)
        return 0.2126f * r + 0.7152f * g + 0.0722f * b
    }

    fun contrastRatio(first: Color, second: Color): Float {
        val l1 = relativeLuminance(first)
        val l2 = relativeLuminance(second)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05f) / (darker + 0.05f)
    }

    fun pickContrastingOnColor(background: Color): Color {
        val perceptualLuma = 0.299f * background.red + 0.587f * background.green + 0.114f * background.blue
        return if (perceptualLuma > 0.55f) {
            Color(0xFF101211)
        } else {
            Color.White
        }
    }

    /**
     * Devuelve `true` cuando el relleno del acento se confunde con [surfaceColor]
     * (por ejemplo negro puro en tema oscuro, blanco puro en tema claro o pasteles muy claros sobre blanco).
     */
    fun isLowSurfaceContrast(accent: Color, surfaceColor: Color): Boolean =
        contrastRatio(accent, surfaceColor) < 1.85f

    /**
     * Color legible para textos, encabezados de sección, iconos y barra de navegación sobre [surfaceColor].
     * Si el acento ya contrasta (>= 3.2:1) se mantiene intacto; en caso contrario ajusta luminancia
     * suavizando la saturación extrema en pasteles para conservar su matiz sin perder identidad.
     */
    fun resolveReadableAccentContent(
        accent: Color,
        darkTheme: Boolean,
        surfaceColor: Color
    ): Color {
        if (contrastRatio(accent, surfaceColor) >= 3.2f) {
            return accent
        }
        return solveHuePreservingContrast(
            accent = accent,
            darkTheme = darkTheme,
            surfaceColor = surfaceColor,
            targetContrast = 3.65f,
            saturationScale = 0.48f
        )
    }

    /**
     * Color de contorno para píldoras, bordes de botones de bajo contraste y pista de Switch activo.
     * En colores como `#ADC6F0` sobre claro produce un tono pizarra celeste coherente (`~#7C8FAF`).
     */
    fun resolveAccentOutline(
        accent: Color,
        darkTheme: Boolean,
        surfaceColor: Color
    ): Color {
        if (contrastRatio(accent, surfaceColor) >= 2.8f) {
            return accent
        }
        return solveHuePreservingContrast(
            accent = accent,
            darkTheme = darkTheme,
            surfaceColor = surfaceColor,
            targetContrast = 2.95f,
            saturationScale = 0.38f
        )
    }

    private fun solveHuePreservingContrast(
        accent: Color,
        darkTheme: Boolean,
        surfaceColor: Color,
        targetContrast: Float,
        saturationScale: Float
    ): Color {
        val (h, s, origL) = rgbToHsl(accent.red, accent.green, accent.blue)
        val adjustedS = when {
            s <= 0.05f -> 0f
            !darkTheme && origL > 0.70f -> (s * saturationScale).coerceIn(0.16f, 0.44f)
            darkTheme && origL < 0.28f -> (s * saturationScale).coerceIn(0.16f, 0.48f)
            else -> s
        }
        return solveLightnessForContrast(
            h = h,
            s = adjustedS,
            origL = origL,
            darkTheme = darkTheme,
            surfaceColor = surfaceColor,
            targetContrast = targetContrast
        )
    }

    private fun solveLightnessForContrast(
        h: Float,
        s: Float,
        origL: Float,
        darkTheme: Boolean,
        surfaceColor: Color,
        targetContrast: Float
    ): Color {
        val effectiveTarget = targetContrast.coerceIn(1.5f, 12.0f)
        return if (!darkTheme) {
            var low = 0.0f
            var high = origL.coerceIn(0.0f, 1.0f)
            var best = hslToColor(h, s, low)
            if (contrastRatio(best, surfaceColor) < effectiveTarget) {
                return best
            }
            repeat(18) {
                val mid = (low + high) * 0.5f
                val candidate = hslToColor(h, s, mid)
                if (contrastRatio(candidate, surfaceColor) >= effectiveTarget) {
                    best = candidate
                    low = mid
                } else {
                    high = mid
                }
            }
            best
        } else {
            var low = origL.coerceIn(0.0f, 1.0f)
            var high = 1.0f
            var best = hslToColor(h, s, high)
            if (contrastRatio(best, surfaceColor) < effectiveTarget) {
                return best
            }
            repeat(18) {
                val mid = (low + high) * 0.5f
                val candidate = hslToColor(h, s, mid)
                if (contrastRatio(candidate, surfaceColor) >= effectiveTarget) {
                    best = candidate
                    high = mid
                } else {
                    low = mid
                }
            }
            best
        }
    }

    /**
     * Si [rawAccent] tiene menos de [minContrast] frente a [surfaceColor], ajusta únicamente
     * la luminosidad HSL hacia el polo opuesto hasta alcanzar al menos [targetContrast].
     * Mantiene intactos el matiz y la saturación siempre que sea posible.
     */
    fun resolveAccessibleAccent(
        rawAccent: Color,
        darkTheme: Boolean,
        surfaceColor: Color,
        minContrast: Float = 2.0f,
        targetContrast: Float = 4.2f
    ): Color {
        if (contrastRatio(rawAccent, surfaceColor) >= minContrast) {
            return rawAccent
        }

        val (h, s, origL) = rgbToHsl(rawAccent.red, rawAccent.green, rawAccent.blue)
        val effectiveTarget = targetContrast.coerceIn(1.5f, 12.0f)

        return if (!darkTheme) {
            // En tema claro, oscurecer hacia 0f hasta cumplir targetContrast
            var low = 0.0f
            var high = origL.coerceIn(0.0f, 1.0f)
            var best = hslToColor(h, s, low)
            if (contrastRatio(best, surfaceColor) < effectiveTarget) {
                return best
            }
            repeat(18) {
                val mid = (low + high) * 0.5f
                val candidate = hslToColor(h, s, mid)
                if (contrastRatio(candidate, surfaceColor) >= effectiveTarget) {
                    best = candidate
                    low = mid
                } else {
                    high = mid
                }
            }
            best
        } else {
            // En tema oscuro, aclarar hacia 1f hasta cumplir targetContrast
            var low = origL.coerceIn(0.0f, 1.0f)
            var high = 1.0f
            var best = hslToColor(h, s, high)
            if (contrastRatio(best, surfaceColor) < effectiveTarget) {
                return best
            }
            repeat(18) {
                val mid = (low + high) * 0.5f
                val candidate = hslToColor(h, s, mid)
                if (contrastRatio(candidate, surfaceColor) >= effectiveTarget) {
                    best = candidate
                    high = mid
                } else {
                    low = mid
                }
            }
            best
        }
    }

    fun toHexRgb(color: Color): String {
        val r = (color.red * 255f + 0.5f).toInt().coerceIn(0, 255)
        val g = (color.green * 255f + 0.5f).toInt().coerceIn(0, 255)
        val b = (color.blue * 255f + 0.5f).toInt().coerceIn(0, 255)
        return String.format("#%02X%02X%02X", r, g, b)
    }

    private fun rgbToHsl(r: Float, g: Float, b: Float): Triple<Float, Float, Float> {
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val l = (maxC + minC) * 0.5f
        val d = maxC - minC
        if (d <= 0.0001f) {
            return Triple(0f, 0f, l)
        }
        val s = if (l > 0.5f) d / (2f - maxC - minC) else d / (maxC + minC)
        val hRaw = when (maxC) {
            r -> (g - b) / d + (if (g < b) 6f else 0f)
            g -> (b - r) / d + 2f
            else -> (r - g) / d + 4f
        }
        val h = (hRaw / 6f).let { if (it < 0f) it + 1f else if (it > 1f) it - 1f else it }
        return Triple(h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
    }

    private fun hslToColor(h: Float, s: Float, l: Float): Color {
        if (s <= 0.0001f) {
            val v = l.coerceIn(0f, 1f)
            return Color(v, v, v, 1f)
        }
        fun hueToRgb(p: Float, q: Float, tInput: Float): Float {
            var t = tInput
            if (t < 0f) t += 1f
            if (t > 1f) t -= 1f
            return when {
                t < 1f / 6f -> p + (q - p) * 6f * t
                t < 1f / 2f -> q
                t < 2f / 3f -> p + (q - p) * (2f / 3f - t) * 6f
                else -> p
            }
        }
        val q = if (l < 0.5f) l * (1f + s) else l + s - l * s
        val p = 2f * l - q
        val r = hueToRgb(p, q, h + 1f / 3f).coerceIn(0f, 1f)
        val g = hueToRgb(p, q, h).coerceIn(0f, 1f)
        val b = hueToRgb(p, q, h - 1f / 3f).coerceIn(0f, 1f)
        return Color(r, g, b, 1f)
    }

    fun colorsDiffer(a: Color, b: Color): Boolean =
        abs(a.red - b.red) > 0.02f || abs(a.green - b.green) > 0.02f || abs(a.blue - b.blue) > 0.02f
}
