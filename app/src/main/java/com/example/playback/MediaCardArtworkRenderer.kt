package com.example.playback

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.graphics.scale
import com.example.R
import kotlin.math.abs
import kotlin.math.sin

/**
 * Premium 2026 Android System Media Player Artwork & Card Renderer.
 *
 * Renders the compact dark glassmorphism card with:
 * 1. Subtle animated gradient edge-lighting (Orange -> Pink -> Purple -> Blue -> Orange)
 * 2. Dark, readable glass center with subtle shadow elevation
 * 3. Left-aligned circular station artwork with synchronized animated playback ring
 * 4. Small animated audio waveform (Orange -> Pink -> Purple gradient)
 * 5. Compact, professional Live Radio status and AIR broadcast badge
 * 6. High-contrast typography for "Vividh Bharati (विविध भारती)" and station metadata
 */
object MediaCardArtworkRenderer {

    private const val SIZE = 512
    private const val CORNER_RADIUS = 32f

    // Restrained edge lighting colors: Orange -> Pink -> Purple -> Blue -> Orange
    private val EDGE_LIGHTING_COLORS = intArrayOf(
        Color.parseColor("#FF7A00"), // Radiant Orange
        Color.parseColor("#FF2D78"), // Vivid Pink
        Color.parseColor("#8A2BE2"), // Deep Purple
        Color.parseColor("#00B4D8"), // Cyber Blue
        Color.parseColor("#FF7A00")  // Orange loop closure
    )

    private val RING_COLORS = intArrayOf(
        Color.parseColor("#FF7A00"),
        Color.parseColor("#FF2D78"),
        Color.parseColor("#8A2BE2"),
        Color.parseColor("#FF7A00")
    )

    fun render(
        context: Context,
        stationLogo: Bitmap?,
        stationTitle: String,
        category: String,
        slogan: String,
        isPlaying: Boolean,
        phase: Float = 0f
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val cardBounds = RectF(16f, 16f, (SIZE - 16).toFloat(), (SIZE - 16).toFloat())

        // 1. Subtle Outer Shadow Elevation (Low opacity, soft blur)
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(45, 0, 0, 0)
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        val shadowRect = RectF(13f, 13f, (SIZE - 13).toFloat(), (SIZE - 13).toFloat())
        canvas.drawRoundRect(shadowRect, CORNER_RADIUS + 2f, CORNER_RADIUS + 2f, shadowPaint)

        // 2. Card Background: Dark Translucent Glassmorphism (readable center)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 16f, 0f, (SIZE - 16).toFloat(),
                Color.parseColor("#E612141F"), // Deep dark charcoal glass (90% alpha)
                Color.parseColor("#F2171926"), // Bottom glass tint (95% alpha)
                Shader.TileMode.CLAMP
            )
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(cardBounds, CORNER_RADIUS, CORNER_RADIUS, bgPaint)

        // Subtle Glass Highlight Sheen (Top 12% reflection)
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 16f, 0f, 80f,
                Color.parseColor("#26FFFFFF"),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            style = Paint.Style.FILL
        }
        val sheenBounds = RectF(cardBounds.left, cardBounds.top, cardBounds.right, cardBounds.top + 64f)
        canvas.drawRoundRect(sheenBounds, CORNER_RADIUS, CORNER_RADIUS, sheenPaint)

        // 3. Subtle Animated Gradient Edge-Lighting (Strictly along outer card border)
        val sweepShader = SweepGradient(SIZE / 2f, SIZE / 2f, EDGE_LIGHTING_COLORS, null)
        val gradientMatrix = Matrix()
        // Slow transition angle parameterized by phase (0..1)
        gradientMatrix.setRotate(phase * 360f, SIZE / 2f, SIZE / 2f)
        sweepShader.setLocalMatrix(gradientMatrix)

        // Soft outer glow border (low opacity, never neon)
        val glowBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = sweepShader
            style = Paint.Style.STROKE
            strokeWidth = 4.5f
            alpha = if (isPlaying) 90 else 45
        }
        canvas.drawRoundRect(cardBounds, CORNER_RADIUS, CORNER_RADIUS, glowBorderPaint)

        // Crisp inner accent rim
        val innerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = sweepShader
            style = Paint.Style.STROKE
            strokeWidth = 1.8f
            alpha = if (isPlaying) 210 else 110
        }
        canvas.drawRoundRect(cardBounds, CORNER_RADIUS, CORNER_RADIUS, innerBorderPaint)

        // 4. Station Artwork on the Left
        val artCenterX = 132f
        val artCenterY = 256f
        val artRadius = 78f

        val logoBitmap = stationLogo ?: try {
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            BitmapFactory.decodeResource(context.resources, R.drawable.ic_notification_app_logo, opts)
                ?: BitmapFactory.decodeResource(context.resources, R.drawable.ic_wave_app_logo, opts)
        } catch (_: Throwable) {
            null
        }

        // Circular background behind artwork
        val circleBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1C1E2D")
            style = Paint.Style.FILL
        }
        canvas.drawCircle(artCenterX, artCenterY, artRadius, circleBgPaint)

        if (logoBitmap != null) {
            drawCircularBitmap(canvas, logoBitmap, artCenterX, artCenterY, artRadius)
        }

        // 5. Thin Circular Playback Ring around the Artwork
        val ringRadius = artRadius + 9f
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = if (isPlaying) 2.8f else 1.8f
            if (isPlaying) {
                val ringSweep = SweepGradient(artCenterX, artCenterY, RING_COLORS, null)
                val ringMatrix = Matrix().apply {
                    setRotate(-phase * 360f * 1.5f, artCenterX, artCenterY)
                }
                ringSweep.setLocalMatrix(ringMatrix)
                shader = ringSweep
                alpha = 230
            } else {
                color = Color.parseColor("#4DFF7A00")
                alpha = 100
            }
        }
        canvas.drawCircle(artCenterX, artCenterY, ringRadius, ringPaint)

        // 6. Metadata Content (Right pane: X from 232f to 480f)
        val contentLeft = 236f
        val maxContentWidth = (cardBounds.right - contentLeft - 16f)

        // A. Live Radio Status & AIR Broadcast Badge
        val liveBadgeY = 168f
        val liveDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF3B30")
            style = Paint.Style.FILL
            alpha = if (isPlaying) 255 else 160
        }
        canvas.drawCircle(contentLeft + 5f, liveBadgeY - 4f, 4.5f, liveDotPaint)

        val liveTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF453A")
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("LIVE", contentLeft + 14f, liveBadgeY, liveTextPaint)

        val airTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8E96A8")
            textSize = 12f
            typeface = Typeface.DEFAULT
        }
        val categoryLabel = if (category.isNotBlank()) category else "AIR"
        canvas.drawText("• $categoryLabel 📡", contentLeft + 48f, liveBadgeY, airTextPaint)

        // B. Station Title ("Vividh Bharati (विविध भारती)" or current station name)
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 21f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val displayTitle = if (stationTitle.isNotBlank()) stationTitle else "Vividh Bharati (विविध भारती)"
        val elidedTitle = TextUtils.ellipsize(displayTitle, titlePaint, maxContentWidth, TextUtils.TruncateAt.END).toString()
        canvas.drawText(elidedTitle, contentLeft, 218f, titlePaint)

        // C. Network / Slogan Subtitle ("All India Radio (AIR)")
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#B0B8C8")
            textSize = 13.5f
            typeface = Typeface.DEFAULT
        }
        val displaySubtitle = when {
            slogan.isNotBlank() && !slogan.contains("Wave Radio") -> slogan
            category.equals("AIR", ignoreCase = true) -> "All India Radio (AIR) • National Service"
            else -> "All India Radio (AIR)"
        }
        val elidedSubtitle = TextUtils.ellipsize(displaySubtitle, subtitlePaint, maxContentWidth, TextUtils.TruncateAt.END).toString()
        canvas.drawText(elidedSubtitle, contentLeft, 252f, subtitlePaint)

        // D. Animated Audio Waveform (Orange -> Pink -> Purple gradient)
        val waveformStartY = 286f
        val waveformBarWidth = 4.2f
        val waveformSpacing = 5.8f

        val waveformShader = LinearGradient(
            contentLeft, 0f, contentLeft + (5 * (waveformBarWidth + waveformSpacing)), 0f,
            intArrayOf(
                Color.parseColor("#FF7A00"),
                Color.parseColor("#FF2D78"),
                Color.parseColor("#8A2BE2")
            ),
            null,
            Shader.TileMode.CLAMP
        )
        val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = waveformShader
            style = Paint.Style.FILL
        }

        // 5 animated bars
        val heights = if (isPlaying) {
            floatArrayOf(
                5f + 16f * abs(sin(phase * Math.PI * 2.0 + 0.0)).toFloat(),
                5f + 20f * abs(sin(phase * Math.PI * 2.0 + 1.3)).toFloat(),
                5f + 24f * abs(sin(phase * Math.PI * 2.0 + 2.6)).toFloat(),
                5f + 17f * abs(sin(phase * Math.PI * 2.0 + 3.9)).toFloat(),
                5f + 19f * abs(sin(phase * Math.PI * 2.0 + 5.1)).toFloat()
            )
        } else {
            // Frozen / stopped at subtle low height when paused
            floatArrayOf(5f, 5f, 5f, 5f, 5f)
        }

        for (i in heights.indices) {
            val barX = contentLeft + i * (waveformBarWidth + waveformSpacing)
            val barH = heights[i]
            val barRect = RectF(barX, waveformStartY - barH / 2f, barX + waveformBarWidth, waveformStartY + barH / 2f)
            canvas.drawRoundRect(barRect, 2f, 2f, wavePaint)
        }

        val statusTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6F788B")
            textSize = 11.5f
            typeface = Typeface.DEFAULT
        }
        val statusText = if (isPlaying) "Playing • Live Broadcast" else "Paused"
        canvas.drawText(statusText, contentLeft + 52f, waveformStartY + 4f, statusTextPaint)

        // E. Hexagonal Accent Icon on Card Bottom Right
        val badgeY = 345f
        val stationBadgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8892A6")
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("AIR 102.8 • WAVE RADIO", contentLeft, badgeY, stationBadgePaint)

        return bitmap
    }

    private fun drawCircularBitmap(canvas: Canvas, bitmap: Bitmap, cx: Float, cy: Float, radius: Float) {
        val diameter = (radius * 2).toInt()
        val scaled = if (bitmap.width != diameter || bitmap.height != diameter) {
            try {
                bitmap.scale(diameter, diameter)
            } catch (_: Throwable) {
                bitmap
            }
        } else bitmap

        val clipPath = Path().apply {
            addCircle(cx, cy, radius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)
        canvas.drawBitmap(scaled, cx - radius, cy - radius, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        canvas.restore()
    }
}
