package com.example.ui.components

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

sealed interface ShareCardPayload {
    data class Conversion(
        val fromCode: String,
        val fromName: String,
        val fromAmount: String,
        val toCode: String,
        val toName: String,
        val toAmount: String,
        val rateLine: String,
        val sourceBadge: String,
        val timestampText: String,
        val isUsdtActive: Boolean = false
    ) : ShareCardPayload

    data class Market(
        val assetTitle: String,
        val assetSubtitle: String,
        val currentPrice: String,
        val deltaText: String,
        val isPositiveDelta: Boolean,
        val periodLabel: String,
        val sparklineValues: List<Double>,
        val rows: List<Pair<String, String>>,
        val sourceBadge: String,
        val timestampText: String
    ) : ShareCardPayload

    data class Summary(
        val badgeTitle: String,
        val headline: String,
        val subheadline: String?,
        val rows: List<Pair<String, String>>,
        val footerNote: String
    ) : ShareCardPayload
}

/**
 * Renders high-resolution (1080px-wide) PNG cards that mirror Kambio's exact in-app
 * visual design: identical Stone Cream / Petrol Night canvas, sculptural floating cards,
 * real circular currency flags & crypto emblems, centered Warm Apricot swap orb, and
 * signature BCV/USDT droplet pill.
 */
object ShareCardRenderer {

    private const val WIDTH = 1080

    // Exact In-App Kambio Palette (synchronized with ui/theme/Color.kt)
    private val COLOR_CANVAS_LIGHT = Color.parseColor("#ECEAE3")
    private val COLOR_CANVAS_DARK = Color.parseColor("#08141A")

    private val COLOR_CARD1_LIGHT_TOP = Color.parseColor("#FFFFFF")
    private val COLOR_CARD1_LIGHT_BOT = Color.parseColor("#FFF8F0")
    private val COLOR_CARD1_DARK_TOP = Color.parseColor("#1B3745")
    private val COLOR_CARD1_DARK_BOT = Color.parseColor("#132833")

    private val COLOR_SURFACE_LIGHT = Color.parseColor("#FFFFFF")
    private val COLOR_SURFACE_DARK = Color.parseColor("#132833")
    private val COLOR_ELEVATED_DARK = Color.parseColor("#1D3A49")

    private val COLOR_PETROL_DEEP = Color.parseColor("#194756")
    private val COLOR_PETROL_MID = Color.parseColor("#153D4B")
    private val COLOR_PETROL_DARKER = Color.parseColor("#0F2E38")

    private val COLOR_APRICOT_BRIGHT = Color.parseColor("#FFBF73")
    private val COLOR_APRICOT = Color.parseColor("#F5A64B")
    private val COLOR_APRICOT_DEEP = Color.parseColor("#C86D14")
    private val COLOR_PEACH_CREAM = Color.parseColor("#FCE4C9")
    private val COLOR_PEACH_DARK = Color.parseColor("#32261C")

    private val COLOR_INK_LIGHT = Color.parseColor("#102C36")
    private val COLOR_INK_MUTED_LIGHT = Color.parseColor("#475E67")
    private val COLOR_INK_DARK = Color.parseColor("#F4F7F8")
    private val COLOR_INK_MUTED_DARK = Color.parseColor("#B0C5CE")

    private val COLOR_BORDER_LIGHT = Color.parseColor("#C8C3B7")
    private val COLOR_BORDER_DARK = Color.parseColor("#335769")

    private val COLOR_EMERALD_BRIGHT = Color.parseColor("#56E2B3")
    private val COLOR_CORAL_BRIGHT = Color.parseColor("#FF8F80")

    private val shareScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val isSharing = AtomicBoolean(false)
    private const val MAX_CACHED_SHARE_FILES = 8
    private const val SHARE_CACHE_TTL_MS = 600_000L

    fun sharePayloadAsImage(
        context: Context,
        payload: ShareCardPayload,
        darkTheme: Boolean,
        chooserTitle: String = "Compartir imagen"
    ) {
        if (!isSharing.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        shareScope.launch {
            var bitmap: Bitmap? = null
            try {
                bitmap = renderBitmap(appContext, payload, darkTheme)
                val uri = withContext(Dispatchers.IO) {
                    saveToShareCache(appContext, bitmap)
                }
                if (uri != null) {
                    withContext(Dispatchers.Main) {
                        runCatching { launchImageShareIntent(appContext, uri, chooserTitle) }
                    }
                }
            } finally {
                if (bitmap != null && !bitmap.isRecycled) {
                    bitmap.recycle()
                }
                isSharing.set(false)
            }
        }
    }

    fun parseSummaryFromText(rawText: String, fallbackBadge: String = "Resumen"): ShareCardPayload.Summary {
        val lines = rawText.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val cleaned = lines.filterNot {
            it.equals("Kambio", ignoreCase = true) ||
                it.startsWith("Rápida. Clara.", ignoreCase = true) ||
                it.startsWith("Calculado con", ignoreCase = true)
        }

        val rows = mutableListOf<Pair<String, String>>()
        var headline: String? = null
        var subheadline: String? = null

        cleaned.forEach { line ->
            val colonIdx = line.indexOf(':')
            if (colonIdx in 1 until (line.length - 1) && !line.startsWith("1 ")) {
                val key = line.substring(0, colonIdx).trim().removePrefix("•").removePrefix("-").trim()
                val value = line.substring(colonIdx + 1).trim()
                if (headline == null && (key.contains("Vuelto", true) || key.contains("Total", true) || key.contains("Falta", true))) {
                    headline = value
                    subheadline = key
                } else {
                    rows.add(key to value)
                }
            } else if (headline == null) {
                headline = line
            } else if (subheadline == null) {
                subheadline = line
            } else {
                rows.add("" to line)
            }
        }

        val timestamp = SimpleDateFormat("dd MMM · HH:mm", Locale.forLanguageTag("es-VE")).format(Date())
        return ShareCardPayload.Summary(
            badgeTitle = fallbackBadge,
            headline = headline ?: "Kambio",
            subheadline = subheadline,
            rows = rows.take(10),
            footerNote = "Actualizado · $timestamp"
        )
    }

    fun renderBitmap(context: Context, payload: ShareCardPayload, darkTheme: Boolean): Bitmap {
        val dmRegular = runCatching { ResourcesCompat.getFont(context, R.font.dm_sans) }.getOrNull()
            ?: Typeface.SANS_SERIF
        val dmBold = Typeface.create(dmRegular, Typeface.BOLD)
        val dmMedium = Typeface.create(dmRegular, Typeface.NORMAL)
        val monoBold = dmBold

        val height = when (payload) {
            is ShareCardPayload.Conversion -> 900
            is ShareCardPayload.Market -> if (payload.sparklineValues.size >= 2) 1240 else 980
            is ShareCardPayload.Summary -> (680 + payload.rows.size * 80).coerceIn(780, 1480)
        }

        val bitmap = Bitmap.createBitmap(WIDTH, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgColor = if (darkTheme) COLOR_CANVAS_DARK else COLOR_CANVAS_LIGHT
        val inkPrimary = if (darkTheme) COLOR_INK_DARK else COLOR_INK_LIGHT
        val inkMuted = if (darkTheme) COLOR_INK_MUTED_DARK else COLOR_INK_MUTED_LIGHT
        val brandAccent = if (darkTheme) COLOR_APRICOT_BRIGHT else COLOR_APRICOT_DEEP

        // 1. Exact In-App Canvas + Subtle Ambient Radial Glows (NO boxy outer frame!)
        canvas.drawColor(bgColor)
        val topGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                WIDTH * 0.88f,
                height * 0.06f,
                WIDTH * 0.78f,
                intArrayOf(
                    if (darkTheme) Color.argb(128, 25, 71, 86) else Color.argb(145, 252, 228, 201),
                    Color.TRANSPARENT
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), height.toFloat(), topGlowPaint)

        val bottomGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                WIDTH * 0.12f,
                height * 0.92f,
                WIDTH * 0.74f,
                intArrayOf(
                    if (darkTheme) Color.argb(48, 245, 166, 75) else Color.argb(110, 210, 224, 230),
                    Color.TRANSPARENT
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), height.toFloat(), bottomGlowPaint)

        val padX = 56f
        val contentLeft = padX
        val contentRight = WIDTH - padX
        val contentWidth = contentRight - contentLeft
        val headerTop = 54f

        // 2. Exact In-App Top Header (Real App Icon + "Kam" + "bio" + Live Status Dot)
        drawAppHeader(
            context = context,
            canvas = canvas,
            left = contentLeft,
            right = contentRight,
            top = headerTop,
            payload = payload,
            darkTheme = darkTheme,
            inkPrimary = inkPrimary,
            inkMuted = inkMuted,
            brandAccent = brandAccent,
            dmBold = dmBold,
            dmMedium = dmMedium
        )

        val contentStartY = headerTop + 114f

        // 3. Screen-Faithful Body Content
        when (payload) {
            is ShareCardPayload.Conversion -> {
                drawAppLikeConversionCards(
                    canvas = canvas,
                    payload = payload,
                    darkTheme = darkTheme,
                    left = contentLeft,
                    right = contentRight,
                    startY = contentStartY,
                    canvasBgColor = bgColor,
                    inkPrimary = inkPrimary,
                    inkMuted = inkMuted,
                    dmBold = dmBold,
                    dmMedium = dmMedium,
                    monoBold = monoBold
                )
            }

            is ShareCardPayload.Market -> {
                drawMarketContent(
                    canvas = canvas,
                    payload = payload,
                    darkTheme = darkTheme,
                    left = contentLeft,
                    right = contentRight,
                    startY = contentStartY,
                    inkPrimary = inkPrimary,
                    inkMuted = inkMuted,
                    dmBold = dmBold,
                    dmMedium = dmMedium,
                    monoBold = monoBold
                )
            }

            is ShareCardPayload.Summary -> {
                drawSummaryContent(
                    canvas = canvas,
                    payload = payload,
                    darkTheme = darkTheme,
                    left = contentLeft,
                    right = contentRight,
                    startY = contentStartY,
                    inkPrimary = inkPrimary,
                    inkMuted = inkMuted,
                    dmBold = dmBold,
                    dmMedium = dmMedium,
                    monoBold = monoBold
                )
            }
        }

        // 4. Minimalist Clean Brand Footer floating on the canvas
        val footerY = height - 48f
        val footerLeftText = when (payload) {
            is ShareCardPayload.Conversion -> "${payload.sourceBadge} · ${payload.timestampText}"
            is ShareCardPayload.Market -> "${payload.sourceBadge} · ${payload.timestampText}"
            is ShareCardPayload.Summary -> payload.footerNote
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = dmMedium
            textSize = 23f
            color = inkMuted
        }
        canvas.drawText(footerLeftText, contentLeft + 6f, footerY, footerPaint)

        val brandTag = "Kambio"
        val brandTagPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = dmBold
            textSize = 23f
            color = brandAccent
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(brandTag, contentRight - 6f, footerY, brandTagPaint)

        return bitmap
    }

    private fun drawAppHeader(
        context: Context,
        canvas: Canvas,
        left: Float,
        right: Float,
        top: Float,
        payload: ShareCardPayload,
        darkTheme: Boolean,
        inkPrimary: Int,
        inkMuted: Int,
        brandAccent: Int,
        dmBold: Typeface,
        dmMedium: Typeface
    ) {
        val iconSize = 68f
        val iconRect = RectF(left, top + 6f, left + iconSize, top + 6f + iconSize)
        drawKambioAppIcon(context, canvas, iconRect)

        val textX = iconRect.right + 20f
        val titleBaseline = top + 40f

        val part1Paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = dmBold
            textSize = 42f
            color = inkPrimary
            letterSpacing = -0.02f
        }
        val part2Paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = dmBold
            textSize = 42f
            color = brandAccent
            letterSpacing = -0.02f
        }
        canvas.drawText("Kam", textX, titleBaseline, part1Paint)
        canvas.drawText("bio", textX + part1Paint.measureText("Kam"), titleBaseline, part2Paint)

        // Live glowing Apricot status dot + subtitle (exact HomeScreen header style)
        val dotY = top + 66f
        canvas.drawCircle(
            textX + 7f,
            dotY,
            7f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_APRICOT }
        )
        val subText = when (payload) {
            is ShareCardPayload.Conversion -> payload.timestampText
            is ShareCardPayload.Market -> payload.timestampText
            is ShareCardPayload.Summary -> payload.badgeTitle
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = dmMedium
            textSize = 23f
            color = inkMuted
        }
        canvas.drawText(subText, textX + 24f, dotY + 8f, subPaint)

        // Right source capsule pill matching the app's clean pill badges
        val badgeText = when (payload) {
            is ShareCardPayload.Conversion -> payload.sourceBadge
            is ShareCardPayload.Market -> payload.sourceBadge
            is ShareCardPayload.Summary -> payload.badgeTitle
        }
        val badgePaint = fitTextPaint(
            text = badgeText,
            typeface = dmBold,
            color = if (darkTheme) COLOR_APRICOT_BRIGHT else COLOR_PETROL_DEEP,
            maxSize = 22f,
            minSize = 16f,
            maxWidth = (right - left) * 0.36f
        )
        val badgeW = badgePaint.measureText(badgeText) + 42f
        val badgeRect = RectF(right - badgeW, top + 14f, right, top + 66f)
        canvas.drawRoundRect(
            badgeRect,
            26f,
            26f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (darkTheme) Color.argb(46, 245, 166, 75) else COLOR_SURFACE_LIGHT
            }
        )
        canvas.drawRoundRect(
            badgeRect,
            26f,
            26f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = if (darkTheme) Color.argb(115, 255, 191, 115) else COLOR_BORDER_LIGHT
            }
        )
        canvas.drawText(
            badgeText,
            badgeRect.centerX() - badgePaint.measureText(badgeText) / 2f,
            badgeRect.centerY() + 8f,
            badgePaint
        )
    }

    /**
     * Renders the EXACT two-card Kambio converter stack with real circular flags,
     * frosted currency pills, right-aligned amounts, BCV/USDT droplet pill, and
     * mathematically centered glowing Warm Apricot swap orb (↑↓).
     */
    private fun drawAppLikeConversionCards(
        canvas: Canvas,
        payload: ShareCardPayload.Conversion,
        darkTheme: Boolean,
        left: Float,
        right: Float,
        startY: Float,
        canvasBgColor: Int,
        inkPrimary: Int,
        inkMuted: Int,
        dmBold: Typeface,
        dmMedium: Typeface,
        monoBold: Typeface
    ) {
        val contentWidth = right - left
        val cardRadius = 56f
        val cardHeight = 292f
        val cardGap = 24f

        // =========================================================================
        // CARD 1 — SOURCE CURRENCY (Exact match to SculptedConverterCard light/dark)
        // =========================================================================
        val card1 = RectF(left, startY, right, startY + cardHeight)
        val card1Fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                card1.left, card1.top, card1.right, card1.bottom,
                if (darkTheme) intArrayOf(COLOR_CARD1_DARK_TOP, COLOR_CARD1_DARK_BOT)
                else intArrayOf(COLOR_CARD1_LIGHT_TOP, COLOR_CARD1_LIGHT_BOT),
                null,
                Shader.TileMode.CLAMP
            )
            setShadowLayer(
                28f,
                0f,
                12f,
                if (darkTheme) Color.argb(110, 4, 12, 16) else Color.argb(32, 16, 38, 46)
            )
        }
        canvas.drawRoundRect(card1, cardRadius, cardRadius, card1Fill)

        val card1Border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
            shader = LinearGradient(
                card1.left, card1.top, card1.left, card1.bottom,
                if (darkTheme) intArrayOf(Color.parseColor("#3E687D"), Color.parseColor("#284757"))
                else intArrayOf(Color.argb(135, 245, 166, 75), COLOR_BORDER_LIGHT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(card1, cardRadius, cardRadius, card1Border)

        // Card 1 Top Row: Real circular flag + frosted currency pill (left) | 1 USD = ... Bs (right)
        drawAppCurrencyRow(
            canvas = canvas,
            left = card1.left + 40f,
            centerY = card1.top + 86f,
            code = payload.fromCode,
            darkTheme = darkTheme,
            onDarkHero = false,
            dmBold = dmBold
        )

        val ratePaint = fitTextPaint(
            text = payload.rateLine,
            typeface = dmMedium,
            color = inkMuted,
            maxSize = 27f,
            minSize = 18f,
            maxWidth = contentWidth * 0.50f
        ).apply {
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(payload.rateLine, card1.right - 42f, card1.top + 96f, ratePaint)

        // Card 1 Bottom Row: Right-aligned monumental source amount (exact app alignment!)
        val fromAmtPaint = fitTextPaint(
            text = payload.fromAmount,
            typeface = monoBold,
            color = inkPrimary,
            maxSize = 90f,
            minSize = 44f,
            maxWidth = contentWidth - 84f
        ).apply {
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(payload.fromAmount, card1.right - 42f, card1.bottom - 52f, fromAmtPaint)

        // =========================================================================
        // CARD 2 — SIGNATURE DEEP PETROL HERO CARD (#194756 -> #0F2E38)
        // =========================================================================
        val card2Top = card1.bottom + cardGap
        val card2 = RectF(left, card2Top, right, card2Top + cardHeight)
        drawPetrolHeroRect(canvas, card2, radius = cardRadius)

        // Card 2 Top Row: Real circular flag + frosted currency pill (left) | BCV / USDT capsule (right)
        drawAppCurrencyRow(
            canvas = canvas,
            left = card2.left + 40f,
            centerY = card2.top + 92f,
            code = payload.toCode,
            darkTheme = true,
            onDarkHero = true,
            dmBold = dmBold
        )

        // Exact BCV | USDT segmented switch matching HomeScreen's LiquidDropletSwitch
        drawAppBcvUsdtCapsule(
            canvas = canvas,
            right = card2.right - 40f,
            centerY = card2.top + 92f,
            isUsdtActive = payload.isUsdtActive,
            dmBold = dmBold
        )

        // Card 2 Bottom Row: Right-aligned monumental Pure White output amount
        val toAmtPaint = fitTextPaint(
            text = payload.toAmount,
            typeface = monoBold,
            color = Color.WHITE,
            maxSize = 92f,
            minSize = 44f,
            maxWidth = contentWidth - 84f
        ).apply {
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(payload.toAmount, card2.right - 42f, card2.bottom - 52f, toAmtPaint)

        // =========================================================================
        // CENTER GLOWING WARM APRICOT SWAP ORB (↑↓) — Mathematically Centered on Seam
        // =========================================================================
        val orbX = (left + right) / 2f
        val orbY = card1.bottom + (cardGap / 2f)

        // Crisp background cutout border ring matching the app's .border(3.5.dp, background)
        canvas.drawCircle(orbX, orbY, 58f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = canvasBgColor })

        val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                orbX - 48f, orbY - 48f, orbX + 48f, orbY + 48f,
                intArrayOf(COLOR_APRICOT_BRIGHT, COLOR_APRICOT, COLOR_APRICOT_DEEP),
                null,
                Shader.TileMode.CLAMP
            )
            setShadowLayer(26f, 0f, 10f, Color.argb(128, 245, 166, 75))
        }
        canvas.drawCircle(orbX, orbY, 48f, orbPaint)

        // Crisp white bidirectional up/down swap arrows (exact match to Icons.Rounded.SwapVert)
        val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 6.2f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        // Left arrow pointing UP (↑)
        val leftX = orbX - 10f
        val upPath = Path().apply {
            moveTo(leftX, orbY + 13f)
            lineTo(leftX, orbY - 15f)
            moveTo(leftX - 8.5f, orbY - 6.5f)
            lineTo(leftX, orbY - 15.5f)
            lineTo(leftX + 8.5f, orbY - 6.5f)
        }
        canvas.drawPath(upPath, arrowPaint)

        // Right arrow pointing DOWN (↓)
        val rightX = orbX + 10f
        val downPath = Path().apply {
            moveTo(rightX, orbY - 13f)
            lineTo(rightX, orbY + 15f)
            moveTo(rightX - 8.5f, orbY + 6.5f)
            lineTo(rightX, orbY + 15.5f)
            lineTo(rightX + 8.5f, orbY + 6.5f)
        }
        canvas.drawPath(downPath, arrowPaint)
    }

    private fun drawAppCurrencyRow(
        canvas: Canvas,
        left: Float,
        centerY: Float,
        code: String,
        darkTheme: Boolean,
        onDarkHero: Boolean,
        dmBold: Typeface
    ) {
        // 1. Real circular flag / crypto emblem (exact match to CurrencyCircleBadge!)
        val badgeRadius = 36f
        val badgeCx = left + badgeRadius
        drawCircularCurrencyFlag(canvas, badgeCx, centerY, badgeRadius, code)

        // 2. Frosted Currency Pill right beside flag (exact match to CurrencySelectorPill!)
        val pillLeft = badgeCx + badgeRadius + 18f
        val codePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = dmBold
            textSize = 30f
            color = if (onDarkHero || darkTheme) Color.WHITE else COLOR_INK_LIGHT
        }
        val textW = codePaint.measureText(code)
        val pillW = (textW + 64f).coerceAtLeast(118f)
        val pillH = 74f
        val pillRect = RectF(pillLeft, centerY - pillH / 2f, pillLeft + pillW, centerY + pillH / 2f)

        val pillFill = when {
            onDarkHero -> Color.argb(46, 255, 255, 255)
            darkTheme -> Color.parseColor("#1D3C4C")
            else -> COLOR_SURFACE_LIGHT
        }
        val pillStroke = when {
            onDarkHero -> Color.argb(72, 255, 255, 255)
            darkTheme -> Color.argb(60, 255, 255, 255)
            else -> Color.argb(66, 25, 71, 86)
        }
        canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pillFill })
        canvas.drawRoundRect(
            pillRect,
            pillH / 2f,
            pillH / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.2f
                color = pillStroke
            }
        )

        canvas.drawText(
            code,
            pillRect.centerX() - textW / 2f,
            pillRect.centerY() + 10.5f,
            codePaint
        )
    }

    private fun drawAppBcvUsdtCapsule(
        canvas: Canvas,
        right: Float,
        centerY: Float,
        isUsdtActive: Boolean,
        dmBold: Typeface
    ) {
        val capsuleW = 248f
        val capsuleH = 74f
        val rect = RectF(right - capsuleW, centerY - capsuleH / 2f, right, centerY + capsuleH / 2f)

        // Track (exact onDarkHero KambioSegmentedSwitch styling)
        canvas.drawRoundRect(
            rect,
            capsuleH / 2f,
            capsuleH / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(42, 255, 255, 255) }
        )
        canvas.drawRoundRect(
            rect,
            capsuleH / 2f,
            capsuleH / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = Color.argb(76, 255, 255, 255)
            }
        )

        // Concentric active Warm Apricot thumb (flush with zero left/right gap!)
        val inset = 6f
        val halfW = (capsuleW - inset * 2f) / 2f
        val thumbLeft = if (isUsdtActive) rect.left + inset + halfW else rect.left + inset
        val thumbRect = RectF(thumbLeft, rect.top + inset, thumbLeft + halfW, rect.bottom - inset)
        val thumbR = thumbRect.height() / 2f
        val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                thumbRect.left, thumbRect.top, thumbRect.right, thumbRect.bottom,
                intArrayOf(COLOR_APRICOT_BRIGHT, COLOR_APRICOT, COLOR_APRICOT_DEEP),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(thumbRect, thumbR, thumbR, thumbPaint)

        val bcvPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = dmBold
            textSize = 25f
            color = if (!isUsdtActive) Color.WHITE else Color.argb(215, 255, 255, 255)
            textAlign = Paint.Align.CENTER
        }
        val usdtPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = dmBold
            textSize = 25f
            color = if (isUsdtActive) Color.WHITE else Color.argb(215, 255, 255, 255)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("BCV", rect.left + inset + halfW / 2f, rect.centerY() + 9f, bcvPaint)
        canvas.drawText("USDT", rect.left + inset + halfW * 1.5f, rect.centerY() + 9f, usdtPaint)
    }

    /**
     * Draws Kambio's exact circular vector flag / crypto emblem on Android Canvas,
     * matching CurrencyBadge.kt optically and geometrically.
     */
    private fun drawCircularCurrencyFlag(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        code: String
    ) {
        val left = cx - radius
        val top = cy - radius
        val d = radius * 2f

        val clipPath = Path().apply { addCircle(cx, cy, radius, Path.Direction.CW) }
        val save = canvas.save()
        canvas.clipPath(clipPath)

        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        when (code.uppercase(Locale.ROOT)) {
            "USD" -> {
                val stripes = 11
                val stripeH = d / stripes
                for (i in 0 until stripes) {
                    p.color = if (i % 2 == 0) Color.parseColor("#C81E32") else Color.WHITE
                    canvas.drawRect(left, top + i * stripeH, left + d, top + (i + 1) * stripeH + 1f, p)
                }
                val cantonW = d * 0.52f
                val cantonH = stripeH * 6f
                p.color = Color.parseColor("#1A346B")
                canvas.drawRect(left, top, left + cantonW, top + cantonH, p)
                p.color = Color.WHITE
                val dotR = d * 0.026f
                for (row in 0..2) {
                    for (col in 0..2) {
                        canvas.drawCircle(
                            left + cantonW * (0.36f + col * 0.24f),
                            top + cantonH * (0.36f + row * 0.23f),
                            dotR,
                            p
                        )
                    }
                }
            }

            "VES", "BS" -> {
                val band = d / 3f
                p.color = Color.parseColor("#F7C927")
                canvas.drawRect(left, top, left + d, top + band + 1f, p)
                p.color = Color.parseColor("#0E3386")
                canvas.drawRect(left, top + band, left + d, top + band * 2f + 1f, p)
                p.color = Color.parseColor("#CF142B")
                canvas.drawRect(left, top + band * 2f, left + d, top + d + 1f, p)

                p.color = Color.WHITE
                val starR = d * 0.032f
                val arcCx = left + d * 0.5f
                val arcCy = top + d * 0.675f
                val arcR = d * 0.235f
                for (i in 0 until 8) {
                    val t = i.toDouble() / 7.0
                    val rad = (-144.0 + t * 108.0) * PI / 180.0
                    canvas.drawCircle(
                        arcCx + (arcR * cos(rad)).toFloat(),
                        arcCy + (arcR * sin(rad)).toFloat(),
                        starR,
                        p
                    )
                }
            }

            "EUR" -> {
                p.color = Color.parseColor("#003399")
                canvas.drawRect(left, top, left + d, top + d, p)
                p.color = Color.parseColor("#FFCC00")
                val ringR = d * 0.30f
                val starR = d * 0.036f
                for (i in 0 until 12) {
                    val rad = (i * 30.0) * PI / 180.0
                    canvas.drawCircle(
                        cx + (ringR * cos(rad)).toFloat(),
                        cy + (ringR * sin(rad)).toFloat(),
                        starR,
                        p
                    )
                }
            }

            "COP" -> {
                p.color = Color.parseColor("#FCD116")
                canvas.drawRect(left, top, left + d, top + d * 0.50f + 1f, p)
                p.color = Color.parseColor("#003893")
                canvas.drawRect(left, top + d * 0.50f, left + d, top + d * 0.75f + 1f, p)
                p.color = Color.parseColor("#CE1126")
                canvas.drawRect(left, top + d * 0.75f, left + d, top + d + 1f, p)
            }

            "USDT" -> {
                p.shader = LinearGradient(
                    left, top, left + d, top + d,
                    intArrayOf(Color.parseColor("#2ED1A0"), Color.parseColor("#198A67")),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(left, top, left + d, top + d, p)
                p.shader = null
                p.color = Color.WHITE
                p.style = Paint.Style.STROKE
                p.strokeCap = Paint.Cap.ROUND

                p.strokeWidth = d * 0.068f
                val ovalW = d * 0.54f
                val ovalH = d * 0.16f
                val ovalCy = cy - d * 0.03f
                canvas.drawOval(RectF(cx - ovalW / 2f, ovalCy - ovalH / 2f, cx + ovalW / 2f, ovalCy + ovalH / 2f), p)

                p.strokeWidth = d * 0.095f
                val topY = cy - d * 0.20f
                val botY = cy + d * 0.24f
                val barHalfW = d * 0.21f
                canvas.drawLine(cx - barHalfW, topY, cx + barHalfW, topY, p)
                canvas.drawLine(cx, topY, cx, botY, p)
            }

            "BTC" -> {
                p.shader = LinearGradient(
                    left, top, left + d, top + d,
                    intArrayOf(Color.parseColor("#FFB43B"), Color.parseColor("#E67700")),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(left, top, left + d, top + d, p)
                val btcPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    typeface = Typeface.DEFAULT_BOLD
                    textSize = d * 0.58f
                    textAlign = Paint.Align.CENTER
                }
                canvas.save()
                canvas.rotate(-8f, cx, cy)
                canvas.drawText("₿", cx, cy + d * 0.21f, btcPaint)
                canvas.restore()
            }

            else -> {
                p.color = COLOR_PETROL_DEEP
                canvas.drawRect(left, top, left + d, top + d, p)
                val fallbackPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    typeface = Typeface.DEFAULT_BOLD
                    textSize = d * 0.34f
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(code.take(3), cx, cy + d * 0.12f, fallbackPaint)
            }
        }

        canvas.restoreToCount(save)

        // Subtle circular rim matching CurrencyBadge.kt
        canvas.drawCircle(
            cx,
            cy,
            radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = Color.argb(54, 255, 255, 255)
            }
        )
    }

    private fun drawKambioAppIcon(context: Context, canvas: Canvas, destRect: RectF) {
        val corner = destRect.width() * 0.28f
        val appBmp = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.kambio_app_icon)
        }.getOrNull()

        if (appBmp != null) {
            val clipPath = Path().apply { addRoundRect(destRect, corner, corner, Path.Direction.CW) }
            val save = canvas.save()
            canvas.clipPath(clipPath)
            val src = Rect(0, 0, appBmp.width, appBmp.height)
            val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(appBmp, src, destRect, bmpPaint)
            canvas.restoreToCount(save)
            appBmp.recycle()
        } else {
            // Fallback vector emblem in Petrol + Apricot if bitmap decode unavailable
            val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    destRect.left, destRect.top, destRect.right, destRect.bottom,
                    intArrayOf(COLOR_PETROL_DEEP, COLOR_PETROL_DARKER),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(destRect, corner, corner, bg)
            val kPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_APRICOT_BRIGHT
                typeface = Typeface.DEFAULT_BOLD
                textSize = destRect.width() * 0.56f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("K", destRect.centerX(), destRect.centerY() + destRect.height() * 0.20f, kPaint)
        }
    }

    private fun drawMarketContent(
        canvas: Canvas,
        payload: ShareCardPayload.Market,
        darkTheme: Boolean,
        left: Float,
        right: Float,
        startY: Float,
        inkPrimary: Int,
        inkMuted: Int,
        dmBold: Typeface,
        dmMedium: Typeface,
        monoBold: Typeface
    ) {
        val contentWidth = right - left
        val hasChart = payload.sparklineValues.size >= 2

        val heroHeight = if (hasChart) 560f else 280f
        val heroRect = RectF(left, startY, right, startY + heroHeight)
        drawPetrolHeroRect(canvas, heroRect, radius = 48f)

        val innerLeft = heroRect.left + 40f
        val innerRight = heroRect.right - 40f
        val innerWidth = innerRight - innerLeft
        var heroY = heroRect.top + 58f

        val assetTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = dmBold
            textSize = 32f
            color = Color.argb(225, 255, 255, 255)
        }
        canvas.drawText(payload.assetTitle, innerLeft, heroY, assetTitlePaint)

        if (payload.deltaText.isNotBlank()) {
            val badgeInk = if (payload.isPositiveDelta) COLOR_EMERALD_BRIGHT else COLOR_CORAL_BRIGHT
            val badgeArrow = if (payload.isPositiveDelta) "▲ " else "▼ "
            val fullDelta = "$badgeArrow${payload.deltaText}"
            val deltaPaint = fitTextPaint(
                text = fullDelta,
                typeface = dmBold,
                color = badgeInk,
                maxSize = 24f,
                minSize = 17f,
                maxWidth = innerWidth * 0.48f
            )
            val dW = deltaPaint.measureText(fullDelta) + 34f
            val dRect = RectF(innerRight - dW, heroY - 32f, innerRight, heroY + 14f)
            canvas.drawRoundRect(
                dRect,
                23f,
                23f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(48, Color.red(badgeInk), Color.green(badgeInk), Color.blue(badgeInk))
                }
            )
            canvas.drawText(fullDelta, dRect.left + 17f, dRect.centerY() + 8f, deltaPaint)
        }

        heroY += 96f
        val pricePaint = fitTextPaint(
            text = payload.currentPrice,
            typeface = monoBold,
            color = Color.WHITE,
            maxSize = 84f,
            minSize = 44f,
            maxWidth = innerWidth
        )
        canvas.drawText(payload.currentPrice, innerLeft, heroY, pricePaint)

        val periodSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = dmMedium
            textSize = 23f
            color = COLOR_APRICOT_BRIGHT
        }
        canvas.drawText("${payload.assetSubtitle} · Tendencia ${payload.periodLabel}", innerLeft, heroY + 38f, periodSubPaint)

        if (hasChart) {
            val chartRect = RectF(innerLeft, heroY + 66f, innerRight, heroRect.bottom - 34f)
            drawApricotHeroChart(
                canvas = canvas,
                rect = chartRect,
                values = payload.sparklineValues,
                dmMedium = dmMedium
            )
        }

        var gridY = heroRect.bottom + 34f
        val sectionTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = dmBold
            textSize = 26f
            color = inkPrimary
        }
        canvas.drawText("Referencias del día", left + 6f, gridY + 24f, sectionTitlePaint)
        gridY += 48f

        val rowsToShow = payload.rows.take(4)
        val colGap = 20f
        val cellW = (contentWidth - colGap) / 2f
        val cellH = 132f

        rowsToShow.forEachIndexed { idx, (label, value) ->
            val col = idx % 2
            val row = idx / 2
            val cellLeft = left + col * (cellW + colGap)
            val cellTop = gridY + row * (cellH + 20f)
            val cellRect = RectF(cellLeft, cellTop, cellLeft + cellW, cellTop + cellH)
            drawAppSurfaceTile(canvas, cellRect, darkTheme, radius = 32f)

            val cellLabelPaint = fitTextPaint(
                text = label,
                typeface = dmMedium,
                color = inkMuted,
                maxSize = 23f,
                minSize = 17f,
                maxWidth = cellW - 48f
            )
            canvas.drawText(label, cellRect.left + 26f, cellRect.top + 46f, cellLabelPaint)

            val cellValPaint = fitTextPaint(
                text = value,
                typeface = monoBold,
                color = inkPrimary,
                maxSize = 36f,
                minSize = 22f,
                maxWidth = cellW - 48f
            )
            canvas.drawText(value, cellRect.left + 26f, cellRect.bottom - 30f, cellValPaint)
        }
    }

    private fun drawSummaryContent(
        canvas: Canvas,
        payload: ShareCardPayload.Summary,
        darkTheme: Boolean,
        left: Float,
        right: Float,
        startY: Float,
        inkPrimary: Int,
        inkMuted: Int,
        dmBold: Typeface,
        dmMedium: Typeface,
        monoBold: Typeface
    ) {
        val contentWidth = right - left

        val heroH = if (!payload.subheadline.isNullOrBlank()) 220f else 184f
        val heroRect = RectF(left, startY, right, startY + heroH)
        drawPetrolHeroRect(canvas, heroRect, radius = 44f)

        var heroCursor = heroRect.top + 58f
        if (!payload.subheadline.isNullOrBlank()) {
            val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = dmMedium
                textSize = 25f
                color = COLOR_APRICOT_BRIGHT
            }
            canvas.drawText(payload.subheadline, heroRect.left + 38f, heroCursor, subPaint)
            heroCursor += 68f
        } else {
            heroCursor += 44f
        }

        val headPaint = fitTextPaint(
            text = payload.headline,
            typeface = monoBold,
            color = Color.WHITE,
            maxSize = 64f,
            minSize = 32f,
            maxWidth = contentWidth - 76f
        )
        canvas.drawText(payload.headline, heroRect.left + 38f, heroCursor + 24f, headPaint)

        var cursorY = heroRect.bottom + 24f
        val keyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = dmMedium
            textSize = 25f
            color = inkMuted
        }

        payload.rows.forEach { (k, v) ->
            val rowRect = RectF(left, cursorY, right, cursorY + 68f)
            drawAppSurfaceTile(canvas, rowRect, darkTheme, radius = 24f)
            if (k.isBlank()) {
                val singlePaint = fitTextPaint(v, dmMedium, inkPrimary, 25f, 19f, contentWidth - 52f)
                canvas.drawText(v, rowRect.left + 26f, rowRect.centerY() + 9f, singlePaint)
            } else {
                canvas.drawText(k, rowRect.left + 26f, rowRect.centerY() + 9f, keyPaint)
                val rightFitted = fitTextPaint(v, dmBold, inkPrimary, 26f, 18f, contentWidth * 0.56f).apply {
                    textAlign = Paint.Align.RIGHT
                }
                canvas.drawText(v, rowRect.right - 26f, rowRect.centerY() + 9f, rightFitted)
            }
            cursorY += 80f
        }
    }

    private fun drawPetrolHeroRect(canvas: Canvas, rect: RectF, radius: Float) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                intArrayOf(COLOR_PETROL_DEEP, COLOR_PETROL_MID, COLOR_PETROL_DARKER),
                null,
                Shader.TileMode.CLAMP
            )
            setShadowLayer(30f, 0f, 14f, Color.argb(80, 10, 32, 40))
        }
        canvas.drawRoundRect(rect, radius, radius, bgPaint)

        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.4f
            shader = LinearGradient(
                rect.left, rect.top, rect.left, rect.bottom,
                intArrayOf(
                    Color.argb(64, 255, 255, 255),
                    Color.argb(52, 245, 166, 75),
                    Color.argb(24, 255, 255, 255)
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, rimPaint)
    }

    private fun drawAppSurfaceTile(
        canvas: Canvas,
        rect: RectF,
        darkTheme: Boolean,
        radius: Float
    ) {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (darkTheme) COLOR_SURFACE_DARK else COLOR_SURFACE_LIGHT
            setShadowLayer(
                14f,
                0f,
                6f,
                if (darkTheme) Color.argb(72, 4, 10, 14) else Color.argb(20, 16, 38, 46)
            )
        }
        canvas.drawRoundRect(rect, radius, radius, fillPaint)
        canvas.drawRoundRect(
            rect,
            radius,
            radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = if (darkTheme) COLOR_BORDER_DARK else COLOR_BORDER_LIGHT
            }
        )
    }

    private fun drawApricotHeroChart(
        canvas: Canvas,
        rect: RectF,
        values: List<Double>,
        dmMedium: Typeface
    ) {
        val innerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(18, 255, 255, 255)
        }
        canvas.drawRoundRect(rect, 28f, 28f, innerBg)

        val min = values.minOrNull() ?: 0.0
        val max = values.maxOrNull() ?: 1.0
        val span = (max - min).takeIf { it > 0.0001 } ?: 1.0

        val padX = 28f
        val padTop = 34f
        val padBottom = 38f
        val drawW = (rect.width() - padX * 2).coerceAtLeast(1f)
        val drawH = (rect.height() - padTop - padBottom).coerceAtLeast(1f)

        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(46, 255, 255, 255)
            strokeWidth = 1.6f
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(10f, 12f), 0f)
        }
        for (i in 0..2) {
            val y = rect.top + padTop + (drawH / 2f) * i
            canvas.drawLine(rect.left + padX, y, rect.right - padX, y, gridPaint)
        }

        val pts = values.mapIndexed { idx, v ->
            val x = rect.left + padX + (idx.toFloat() / (values.size - 1).toFloat()) * drawW
            val norm = ((v - min) / span).toFloat().coerceIn(0f, 1f)
            val y = rect.top + padTop + drawH - norm * drawH
            x to y
        }

        val linePath = Path().apply {
            moveTo(pts.first().first, pts.first().second)
            for (i in 0 until pts.lastIndex) {
                val (x0, y0) = pts[i]
                val (x1, y1) = pts[i + 1]
                val midX = (x0 + x1) / 2f
                cubicTo(midX, y0, midX, y1, x1, y1)
            }
        }

        val fillPath = Path(linePath).apply {
            lineTo(pts.last().first, rect.bottom - 14f)
            lineTo(pts.first().first, rect.bottom - 14f)
            close()
        }

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, rect.top + padTop, 0f, rect.bottom,
                intArrayOf(
                    Color.argb(92, 245, 166, 75),
                    Color.argb(18, 245, 166, 75),
                    Color.TRANSPARENT
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(fillPath, fillPaint)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_APRICOT
            style = Paint.Style.STROKE
            strokeWidth = 7.5f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawPath(linePath, strokePaint)

        val (endX, endY) = pts.last()
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                endX, endY, 34f,
                intArrayOf(Color.argb(145, 255, 191, 115), Color.TRANSPARENT),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(endX, endY, 34f, haloPaint)
        canvas.drawCircle(endX, endY, 13f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_APRICOT })
        canvas.drawCircle(endX, endY, 5.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })

        val rangeLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = dmMedium
            textSize = 19f
            color = Color.argb(175, 255, 255, 255)
        }
        val minStr = String.format(Locale.forLanguageTag("es-VE"), "Mín: %,.2f", min)
        val maxStr = String.format(Locale.forLanguageTag("es-VE"), "Máx: %,.2f", max)
        canvas.drawText(minStr, rect.left + padX, rect.bottom - 12f, rangeLabelPaint)
        rangeLabelPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(maxStr, rect.right - padX, rect.bottom - 12f, rangeLabelPaint)
    }

    private fun fitTextPaint(
        text: String,
        typeface: Typeface,
        color: Int,
        maxSize: Float,
        minSize: Float,
        maxWidth: Float
    ): TextPaint {
        var size = maxSize
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            this.color = color
            this.textSize = size
            this.fontFeatureSettings = "tnum"
        }
        while (size > minSize && paint.measureText(text) > maxWidth) {
            size -= 2f
            paint.textSize = size
        }
        return paint
    }

    private fun saveToShareCache(context: Context, bitmap: Bitmap): Uri? {
        return runCatching {
            val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
            val now = System.currentTimeMillis()
            val existing = dir.listFiles()?.sortedByDescending { it.lastModified() }.orEmpty()
            existing.forEachIndexed { index, old ->
                if (index >= MAX_CACHED_SHARE_FILES - 1 || (now - old.lastModified()) > SHARE_CACHE_TTL_MS) {
                    old.delete()
                }
            }
            val file = File(dir, "kambio_$now.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull()
    }

    private fun launchImageShareIntent(context: Context, uri: Uri, chooserTitle: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newUri(context.contentResolver, "Kambio", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }
}
