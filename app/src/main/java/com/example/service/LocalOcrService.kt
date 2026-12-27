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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.max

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
        try {
            if (isImageTooDark(bitmap)) {
                return@withContext OcrScanOutcome.TooDark
            }
            val inputImage = InputImage.fromBitmap(bitmap, 0)
            processInputImage(inputImage)
        } catch (e: Exception) {
            OcrScanOutcome.Error("No se pudo procesar la imagen localmente: ${e.localizedMessage ?: "error desconocido"}")
        }
    }

    suspend fun analyzeUri(context: Context, uri: Uri): OcrScanOutcome = withContext(Dispatchers.IO) {
        try {
            val bitmap = decodeSampledBitmap(context, uri)
            if (bitmap != null && isImageTooDark(bitmap)) {
                bitmap.recycle()
                return@withContext OcrScanOutcome.TooDark
            }
            bitmap?.recycle()
            val inputImage = InputImage.fromFilePath(context, uri)
            processInputImage(inputImage)
        } catch (e: Exception) {
            OcrScanOutcome.Error("No se pudo abrir la imagen seleccionada.")
        }
    }

    private suspend fun processInputImage(inputImage: InputImage): OcrScanOutcome =
        suspendCancellableCoroutine { cont ->
            recognizer.process(inputImage)
                .addOnSuccessListener { visionText ->
                    val raw = visionText.text
                    val parsed = OcrPriceParser.parse(raw)
                    if (parsed.primary == null) {
                        cont.resume(OcrScanOutcome.Unreadable(raw))
                    } else {
                        cont.resume(OcrScanOutcome.Success(parsed))
                    }
                }
                .addOnFailureListener { ex ->
                    cont.resume(
                        OcrScanOutcome.Error(
                            "Error al leer la imagen en el dispositivo: ${ex.localizedMessage ?: "intenta nuevamente"}"
                        )
                    )
                }
        }

    private fun isImageTooDark(bitmap: Bitmap): Boolean {
        val sampleWidth = 64
        val sampleHeight = max(1, (bitmap.height * sampleWidth) / max(1, bitmap.width))
        val scaled = Bitmap.createScaledBitmap(bitmap, sampleWidth, sampleHeight, false)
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
        if (scaled !== bitmap) scaled.recycle()
        val avgLuma = totalLuma / max(1, pixelCount)
        return avgLuma < 28.0
    }

    private fun decodeSampledBitmap(context: Context, uri: Uri): Bitmap? {
        return context.contentResolver.openInputStream(uri)?.use { input ->
            val options = BitmapFactory.Options().apply {
                inSampleSize = 4
            }
            BitmapFactory.decodeStream(input, null, options)
        }
    }
}
