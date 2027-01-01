package com.example.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import com.example.domain.OcrParseResult
import com.example.domain.OcrPriceParser
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.roundToInt

sealed interface OcrScanOutcome {
    data class Success(val result: OcrParseResult) : OcrScanOutcome
    data object TooDark : OcrScanOutcome
    data class Unreadable(val rawText: String) : OcrScanOutcome
    data class Error(val message: String) : OcrScanOutcome
}

class LocalOcrService {

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    suspend fun analyzeBitmap(bitmap: Bitmap): OcrScanOutcome = withContext(Dispatchers.Default) {
        if (bitmap.isRecycled) {
            return@withContext OcrScanOutcome.Error("La imagen ya no está disponible. Intenta capturar nuevamente.")
        }
        var workingBitmap: Bitmap? = null
        try {
            workingBitmap = downscaleIfNeeded(bitmap)
            if (isImageTooDark(workingBitmap)) {
                return@withContext OcrScanOutcome.TooDark
            }
            val inputImage = InputImage.fromBitmap(workingBitmap, 0)
            processInputImage(inputImage)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            OcrScanOutcome.Error("No se pudo procesar la imagen localmente: ${e.localizedMessage ?: "error desconocido"}")
        } finally {
            if (workingBitmap != null && workingBitmap !== bitmap && !workingBitmap.isRecycled) {
                workingBitmap.recycle()
            }
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }

    suspend fun analyzeUri(context: Context, uri: Uri): OcrScanOutcome = withContext(Dispatchers.IO) {
        var sampledBitmap: Bitmap? = null
        try {
            sampledBitmap = decodeSampledBitmap(context, uri, MAX_OCR_DIMENSION)
                ?: return@withContext OcrScanOutcome.Error("No se pudo abrir la imagen seleccionada.")
            if (isImageTooDark(sampledBitmap)) {
                return@withContext OcrScanOutcome.TooDark
            }
            val inputImage = InputImage.fromBitmap(sampledBitmap, 0)
            processInputImage(inputImage)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            OcrScanOutcome.Error("No se pudo abrir la imagen seleccionada.")
        } finally {
            if (sampledBitmap != null && !sampledBitmap.isRecycled) {
                sampledBitmap.recycle()
            }
        }
    }

    private suspend fun processInputImage(inputImage: InputImage): OcrScanOutcome =
        suspendCancellableCoroutine { cont ->
            recognizer.process(inputImage)
                .addOnSuccessListener { visionText ->
                    if (!cont.isActive) return@addOnSuccessListener
                    val raw = visionText.text
                    val parsed = OcrPriceParser.parse(raw)
                    if (parsed.primary == null) {
                        cont.resume(OcrScanOutcome.Unreadable(raw))
                    } else {
                        cont.resume(OcrScanOutcome.Success(parsed))
                    }
                }
                .addOnFailureListener { ex ->
                    if (!cont.isActive) return@addOnFailureListener
                    cont.resume(
                        OcrScanOutcome.Error(
                            "Error al leer la imagen en el dispositivo: ${ex.localizedMessage ?: "intenta nuevamente"}"
                        )
                    )
                }
                .addOnCanceledListener {
                    if (!cont.isActive) return@addOnCanceledListener
                    cont.resume(OcrScanOutcome.Error("Escaneo cancelado. Intenta nuevamente."))
                }
        }

    private fun downscaleIfNeeded(bitmap: Bitmap): Bitmap {
        val (targetW, targetH) = computeTargetDimensions(bitmap.width, bitmap.height, MAX_OCR_DIMENSION)
        if (targetW == bitmap.width && targetH == bitmap.height) {
            return bitmap
        }
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun isImageTooDark(bitmap: Bitmap): Boolean {
        val sampleWidth = 64
        val sampleHeight = max(1, (bitmap.height * sampleWidth) / max(1, bitmap.width))
        val scaled = Bitmap.createScaledBitmap(bitmap, sampleWidth, sampleHeight, false)
        return try {
            var totalLuma = 0.0
            val pixelCount = scaled.width * scaled.height
            val pixels = IntArray(pixelCount)
            scaled.getPixels(pixels, 0, scaled.width, 0, 0, scaled.width, scaled.height)
            for (pixel in pixels) {
                val r = Color.red(pixel)
                val g = Color.green(pixel)
                val b = Color.blue(pixel)
                totalLuma += 0.299 * r + 0.587 * g + 0.114 * b
            }
            val avgLuma = totalLuma / max(1, pixelCount)
            avgLuma < 28.0
        } finally {
            if (scaled !== bitmap && !scaled.isRecycled) scaled.recycle()
        }
    }

    private fun decodeSampledBitmap(context: Context, uri: Uri, maxDimension: Int): Bitmap? {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, boundsOptions)
        }
        val inSample = calculateInSampleSize(boundsOptions.outWidth, boundsOptions.outHeight, maxDimension)
        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = inSample }
        val decoded = context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, decodeOptions)
        } ?: return null

        val scaled = downscaleIfNeeded(decoded)
        if (scaled !== decoded && !decoded.isRecycled) {
            decoded.recycle()
        }
        return scaled
    }

    companion object {
        const val MAX_OCR_DIMENSION = 1600

        fun computeTargetDimensions(
            width: Int,
            height: Int,
            maxDimension: Int = MAX_OCR_DIMENSION
        ): Pair<Int, Int> {
            if (width <= 0 || height <= 0 || maxDimension <= 0) return max(1, width) to max(1, height)
            val largest = max(width, height)
            if (largest <= maxDimension) return width to height
            val scale = maxDimension.toDouble() / largest.toDouble()
            return max(1, (width * scale).roundToInt()) to max(1, (height * scale).roundToInt())
        }

        fun calculateInSampleSize(
            rawWidth: Int,
            rawHeight: Int,
            maxDimension: Int = MAX_OCR_DIMENSION
        ): Int {
            if (rawWidth <= 0 || rawHeight <= 0 || maxDimension <= 0) return 1
            var sampleSize = 1
            val largest = max(rawWidth, rawHeight)
            while ((largest / (sampleSize * 2)) >= maxDimension) {
                sampleSize *= 2
            }
            return sampleSize
        }
    }
}
