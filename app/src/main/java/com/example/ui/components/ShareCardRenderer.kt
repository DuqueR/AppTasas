package com.example.ui.components

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
        val timestampText: String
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
 * Renders crisp, 1080px-wide Pinterest/fintech-styled PNG cards using native Android Canvas
 * and shares them via FileProvider as image/png (never plain text).
 */
object ShareCardRenderer {

    private const val WIDTH = 1080

    fun sharePayloadAsImage(
        context: Context,
        payload: ShareCardPayload,
        darkTheme: Boolean,
        chooserTitle: String = "Compartir imagen"
    ) {
        val bitmap = renderBitmap(context, payload, darkTheme)
        val uri = saveToShareCache(context, bitmap)
        bitmap.recycle()
        if (uri != null) {
            launchImageShareIntent(context, uri, chooserTitle)
        }
    }

    /**
     * Converts any structured multi-line text summary (from History, Change Calculator,
     * Shopping List, etc.) into a clean branded fintech PNG card.
     */
    fun parseSummaryFromText(rawText: String, fallbackBadge: String = "Resumen"): ShareCardPayload.Summary {
        val lines = rawText.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }

        val cleaned = lines.filterNot {
            it.equals("Calculadora Venezuela", ignoreCase = true) ||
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
            headline = headline ?: "Calculadora Venezuela",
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

        val height = when (payload) {
            is ShareCardPayload.Conversion -> 1080
            is ShareCardPayload.Market -> if (payload.sparklineValues.size >= 2) 1260 else 1080
            is ShareCardPayload.Summary -> (740 + payload.rows.size * 76).coerceIn(820, 1520)
        }

        val bitmap = Bitmap.createBitmap(WIDTH, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Palette matching Editorial Petrol Teal + Warm Apricot + Soft Peach visual direction
        val bgColor = if (darkTheme) Color.parseColor("#0D1E25") else Color.parseColor("#F8F8F6")
        val cardColor = if (darkTheme) Color.parseColor("#142A34") else Color.parseColor("#FFFFFF")
        val innerTileColor = if (darkTheme) Color.parseColor("#194756") else Color.parseColor("#FDEEE0")
        val borderColor = if (darkTheme) Color.parseColor("#254250") else Color.parseColor("#E8E4DC")
        val inkPrimary = if (darkTheme) Color.parseColor("#F5F7F8") else Color.parseColor("#173B47")
        val inkMuted = if (darkTheme) Color.parseColor("#9AB0B9") else Color.parseColor("#6F828A")
        val accent = if (darkTheme) Color.parseColor("#F5A64B") else Color.parseColor("#194756")
        val coral = Color.parseColor("#E26452")
        val green = Color.parseColor("#1A9E73")

        // 1. Canvas Background + Subtle Ambient Radial Glow
        canvas.drawColor(bgColor)
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                WIDTH * 0.5f,
                height * 0.08f,
                WIDTH * 0.78f,
                intArrayOf(
                    if (darkTheme) Color.argb(46, 24, 198, 179) else Color.argb(26, 14, 168, 155),
                    Color.TRANSPARENT
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), height.toFloat(), glowPaint)

        // 2. Outer Sculpted Main Card
        val pad = 56f
        val mainRect = RectF(pad, pad, WIDTH - pad, height - pad)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = cardColor
            setShadowLayer(30f, 0f, 14f, Color.argb(if (darkTheme) 90 else 28, 11, 31, 51))
        }
        canvas.drawRoundRect(mainRect, 54f, 54f, cardPaint)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        canvas.drawRoundRect(mainRect, 54f, 54f, borderPaint)

        // 3. Brand Header inside Card
        val contentLeft = mainRect.left + 54f
        val contentRight = mainRect.right - 54f
        val contentWidth = contentRight - contentLeft
        var cursorY = mainRect.top + 68f

        // Brand emblem circle
        val emblemCenterX = contentLeft + 26f
        val emblemCenterY = cursorY + 22f
        val emblemBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (darkTheme) Color.parseColor("#18C6B3") else Color.parseColor("#0B1F33")
        }
        canvas.drawCircle(emblemCenterX, emblemCenterY, 26f, emblemBgPaint)
        val chartLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (darkTheme) Color.parseColor("#090D14") else Color.parseColor("#18C6B3")
            style = Paint.Style.STROKE
            strokeWidth = 5f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val emblemPath = Path().apply {
            moveTo(emblemCenterX - 11f, emblemCenterY + 6f)
            lineTo(emblemCenterX - 3f, emblemCenterY - 1f)
            lineTo(emblemCenterX + 3f, emblemCenterY + 3f)
            lineTo(emblemCenterX + 11f, emblemCenterY - 8f)
        }
        canvas.drawPath(emblemPath, chartLinePaint)

        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = dmBold
            textSize = 34f
            color = inkPrimary
        }
        canvas.drawText("Calculadora Venezuela", contentLeft + 68f, cursorY + 34f, brandPaint)

        // Right pill badge
        val badgeText = when (payload) {
            is ShareCardPayload.Conversion -> payload.sourceBadge
            is ShareCardPayload.Market -> payload.sourceBadge
            is ShareCardPayload.Summary -> payload.badgeTitle
        }
        val badgeTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = dmBold
            textSize = 24f
            color = accent
        }
        val badgeW = badgeTextPaint.measureText(badgeText) + 42f
        val badgeRect = RectF(contentRight - badgeW, cursorY - 4f, contentRight, cursorY + 46f)
        val badgeFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(if (darkTheme) 38 else 26, Color.red(accent), Color.green(accent), Color.blue(accent))
        }
        canvas.drawRoundRect(badgeRect, 26f, 26f, badgeFill)
        canvas.drawText(
            badgeText,
            badgeRect.left + 21f,
            badgeRect.centerY() + 8.5f,
            badgeTextPaint
        )

        cursorY += 86f

        // Subtle divider
        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            strokeWidth = 2f
        }
        canvas.drawLine(contentLeft, cursorY, contentRight, cursorY, divPaint)
        cursorY += 48f

        when (payload) {
            is ShareCardPayload.Conversion -> {
                // Source tile
                val tile1 = RectF(contentLeft, cursorY, contentRight, cursorY + 220f)
                val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = innerTileColor }
                canvas.drawRoundRect(tile1, 36f, 36f, tilePaint)

                val codePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = dmBold
                    textSize = 30f
                    color = inkPrimary
                }
                val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = dmMedium
                    textSize = 24f
                    color = inkMuted
                }
                canvas.drawText("${payload.fromCode}  ·  ${payload.fromName}", tile1.left + 36f, tile1.top + 60f, subPaint)

                val sourceAmtPaint = fitTextPaint(
                    text = payload.fromAmount,
                    typeface = dmBold,
                    color = inkPrimary,
                    maxSize = 72f,
                    minSize = 38f,
                    maxWidth = contentWidth - 72f
                )
                canvas.drawText(payload.fromAmount, tile1.left + 36f, tile1.top + 166f, sourceAmtPaint)

                // Target tile
                val tile2Top = tile1.bottom + 36f
                val tile2 = RectF(contentLeft, tile2Top, contentRight, tile2Top + 240f)
                canvas.drawRoundRect(tile2, 36f, 36f, tilePaint)
                canvas.drawText("${payload.toCode}  ·  ${payload.toName}", tile2.left + 36f, tile2.top + 64f, subPaint)

                val targetAmtPaint = fitTextPaint(
                    text = payload.toAmount,
                    typeface = dmBold,
                    color = accent,
                    maxSize = 80f,
                    minSize = 40f,
                    maxWidth = contentWidth - 72f
                )
                canvas.drawText(payload.toAmount, tile2.left + 36f, tile2.top + 180f, targetAmtPaint)

                // Overlapping circular arrow badge between tiles
                val circleY = (tile1.bottom + tile2.top) / 2f
                val circleX = (contentLeft + contentRight) / 2f
                val outerRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardColor }
                canvas.drawCircle(circleX, circleY, 44f, outerRingPaint)
                val innerCirclePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (darkTheme) accent else Color.parseColor("#0B1F33")
                }
                canvas.drawCircle(circleX, circleY, 36f, innerCirclePaint)
                val arrowPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = dmBold
                    textSize = 38f
                    color = if (darkTheme) Color.parseColor("#090D14") else Color.WHITE
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("↓", circleX, circleY + 13f, arrowPaint)

                // Rate pill below tile2
                val rateY = tile2.bottom + 54f
                val ratePaint = fitTextPaint(
                    text = payload.rateLine,
                    typeface = dmBold,
                    color = inkPrimary,
                    maxSize = 30f,
                    minSize = 22f,
                    maxWidth = contentWidth
                )
                canvas.drawText(payload.rateLine, contentLeft, rateY, ratePaint)
                canvas.drawText(payload.timestampText, contentLeft, rateY + 46f, subPaint)
            }

            is ShareCardPayload.Market -> {
                val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = dmBold
                    textSize = 42f
                    color = inkPrimary
                }
                val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = dmMedium
                    textSize = 26f
                    color = inkMuted
                }
                canvas.drawText(payload.assetTitle, contentLeft, cursorY + 24f, titlePaint)
                canvas.drawText("${payload.assetSubtitle} · ${payload.periodLabel}", contentLeft, cursorY + 66f, subPaint)

                cursorY += 156f
                val pricePaint = fitTextPaint(
                    text = payload.currentPrice,
                    typeface = dmBold,
                    color = inkPrimary,
                    maxSize = 86f,
                    minSize = 46f,
                    maxWidth = contentWidth
                )
                canvas.drawText(payload.currentPrice, contentLeft, cursorY, pricePaint)

                // Delta pill
                if (payload.deltaText.isNotBlank()) {
                    val dColor = if (payload.isPositiveDelta) green else coral
                    val deltaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = dmBold
                        textSize = 28f
                        color = dColor
                    }
                    val dRect = RectF(
                        contentLeft,
                        cursorY + 24f,
                        contentLeft + deltaPaint.measureText(payload.deltaText) + 40f,
                        cursorY + 76f
                    )
                    val dBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb(30, Color.red(dColor), Color.green(dColor), Color.blue(dColor))
                    }
                    canvas.drawRoundRect(dRect, 26f, 26f, dBg)
                    canvas.drawText(payload.deltaText, dRect.left + 20f, dRect.centerY() + 10f, deltaPaint)
                    cursorY += 108f
                } else {
                    cursorY += 36f
                }

                // Real Bezier chart drawn onto Bitmap when >= 2 real points exist
                if (payload.sparklineValues.size >= 2) {
                    val chartRect = RectF(contentLeft, cursorY, contentRight, cursorY + 240f)
                    drawSparklineOnCanvas(canvas, chartRect, payload.sparklineValues, accent, innerTileColor)
                    cursorY = chartRect.bottom + 42f
                }

                // Summary grid rows (BCV, USDT, EUR, BTC)
                val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = innerTileColor }
                val rowTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = dmMedium
                    textSize = 26f
                    color = inkMuted
                }
                val rowValPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = dmBold
                    textSize = 30f
                    color = inkPrimary
                    textAlign = Paint.Align.RIGHT
                }

                payload.rows.take(4).forEach { (k, v) ->
                    val r = RectF(contentLeft, cursorY, contentRight, cursorY + 74f)
                    canvas.drawRoundRect(r, 22f, 22f, tilePaint)
                    canvas.drawText(k, r.left + 26f, r.centerY() + 9f, rowTitlePaint)
                    canvas.drawText(v, r.right - 26f, r.centerY() + 10f, rowValPaint)
                    cursorY += 88f
                }
            }

            is ShareCardPayload.Summary -> {
                val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = dmMedium
                    textSize = 28f
                    color = inkMuted
                }
                if (!payload.subheadline.isNullOrBlank()) {
                    canvas.drawText(payload.subheadline, contentLeft, cursorY + 12f, subPaint)
                    cursorY += 54f
                }

                val headPaint = fitTextPaint(
                    text = payload.headline,
                    typeface = dmBold,
                    color = accent,
                    maxSize = 68f,
                    minSize = 34f,
                    maxWidth = contentWidth
                )
                canvas.drawText(payload.headline, contentLeft, cursorY + 42f, headPaint)
                cursorY += 96f

                val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = innerTileColor }
                val keyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = dmMedium
                    textSize = 26f
                    color = inkMuted
                }
                val valPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = dmBold
                    textSize = 28f
                    color = inkPrimary
                    textAlign = Paint.Align.RIGHT
                }

                payload.rows.forEach { (k, v) ->
                    val rowRect = RectF(contentLeft, cursorY, contentRight, cursorY + 66f)
                    canvas.drawRoundRect(rowRect, 20f, 20f, tilePaint)
                    if (k.isBlank()) {
                        val singlePaint = fitTextPaint(v, dmMedium, inkPrimary, 26f, 20f, contentWidth - 48f)
                        canvas.drawText(v, rowRect.left + 24f, rowRect.centerY() + 9f, singlePaint)
                    } else {
                        canvas.drawText(k, rowRect.left + 24f, rowRect.centerY() + 9f, keyPaint)
                        val rightFitted = fitTextPaint(v, dmBold, inkPrimary, 27f, 19f, contentWidth * 0.56f).apply {
                            textAlign = Paint.Align.RIGHT
                        }
                        canvas.drawText(v, rowRect.right - 24f, rowRect.centerY() + 9f, rightFitted)
                    }
                    cursorY += 78f
                }
            }
        }

        // 4. Footer signature pinned cleanly to bottom of main card
        val footerY = mainRect.bottom - 48f
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = dmMedium
            textSize = 23f
            color = inkMuted
        }
        val footerLeftText = when (payload) {
            is ShareCardPayload.Summary -> payload.footerNote
            is ShareCardPayload.Market -> payload.timestampText
            is ShareCardPayload.Conversion -> "Rápida. Clara. Sin conexión."
        }
        canvas.drawText(footerLeftText, contentLeft, footerY, footerPaint)

        val rightTagPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = dmBold
            textSize = 23f
            color = accent
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("Calculadora Venezuela", contentRight, footerY, rightTagPaint)

        return bitmap
    }

    private fun drawSparklineOnCanvas(
        canvas: Canvas,
        rect: RectF,
        values: List<Double>,
        accentColor: Int,
        tileColor: Int
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tileColor }
        canvas.drawRoundRect(rect, 32f, 32f, bgPaint)

        val min = values.minOrNull() ?: 0.0
        val max = values.maxOrNull() ?: 1.0
        val span = (max - min).takeIf { it > 0.0001 } ?: 1.0

        val padX = 32f
        val padY = 34f
        val drawW = (rect.width() - padX * 2).coerceAtLeast(1f)
        val drawH = (rect.height() - padY * 2).coerceAtLeast(1f)

        val pts = values.mapIndexed { idx, v ->
            val x = rect.left + padX + (idx.toFloat() / (values.size - 1).toFloat()) * drawW
            val norm = ((v - min) / span).toFloat().coerceIn(0f, 1f)
            val y = rect.top + padY + drawH - norm * drawH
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
                0f, rect.top + padY, 0f, rect.bottom,
                Color.argb(72, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(fillPath, fillPaint)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.STROKE
            strokeWidth = 7f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawPath(linePath, strokePaint)

        // End point dot
        val (endX, endY) = pts.last()
        canvas.drawCircle(endX, endY, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor })
        canvas.drawCircle(endX, endY, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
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
            // Keep cache tidy by deleting older temporary PNGs
            dir.listFiles()?.forEach { old ->
                if (System.currentTimeMillis() - old.lastModified() > 600_000L) {
                    old.delete()
                }
            }
            val file = File(dir, "calculadora_venezuela_${System.currentTimeMillis()}.png")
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
            clipData = ClipData.newUri(context.contentResolver, "Calculadora Venezuela", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }
}
