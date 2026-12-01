package com.example.mlogger.services

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.Telephony
import android.util.Log
import com.example.mlogger.data.ExtractedTransaction
import com.example.mlogger.data.ExtractionSource
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class OcrExtractionResult(
    val rawText: String = "",
    val transactions: List<ExtractedTransaction> = emptyList(),
    val errorMessage: String? = null
)

object DocumentExtractionService {

    private val textRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    /**
     * Extracts financial transactions from an image or screenshot using ML Kit.
     * Returns backward-compatible transaction list.
     */
    suspend fun extractFromImage(context: Context, uri: Uri): List<ExtractedTransaction> {
        return extractFromImageDetailed(context, uri).transactions
    }

    /**
     * Detailed OCR extraction returning raw text, transactions, and explicit error messages.
     * Uses spatial bounding-box reconstruction, dark-mode contrast normalization, and zoomed
     * hero-region verification to handle cluttered UPI screenshots and prevent phantom digits.
     */
    suspend fun extractFromImageDetailed(context: Context, uri: Uri): OcrExtractionResult {
        return withContext(Dispatchers.IO) {
            var tempFile: File? = null
            var uprightBitmap: Bitmap? = null
            var contrastBitmap: Bitmap? = null
            try {
                // Step 1: Copy stream to seekable cache file to handle SAF content URIs reliably
                tempFile = File.createTempFile("ocr_input_", ".jpg", context.cacheDir)
                val inputStream = context.contentResolver.openInputStream(uri)
                    ?: return@withContext OcrExtractionResult(errorMessage = "Could not open image file from storage.")

                inputStream.use { input ->
                    tempFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }

                // Step 2: Decode upright bitmap at high resolution (max 2560px) so bounding boxes match pixels
                uprightBitmap = decodeUprightBitmap(tempFile.absolutePath, maxDim = 2560)
                if (uprightBitmap == null) {
                    Log.e("DocumentExtraction", "Unable to decode bitmap from URI: $uri")
                    return@withContext OcrExtractionResult(errorMessage = "Failed to load and decode image.")
                }

                // Step 3: Primary OCR pass with spatial line/symbol extraction
                val visionText1 = com.google.android.gms.tasks.Tasks.await(
                    textRecognizer.process(InputImage.fromBitmap(uprightBitmap, 0))
                )
                val obs1 = extractOcrObservations(visionText1, uprightBitmap.width, uprightBitmap.height)
                val verifiedObs1 = verifyTopAmountObservationWithCrop(uprightBitmap, obs1)
                val bestObs = verifiedObs1
                var bestRawText = if (verifiedObs1.isNotEmpty()) {
                    FinancialTextParser.reconstructVisualRows(verifiedObs1).joinToString("\n") { it.text }
                } else {
                    visionText1.text
                }
                var bestTransactions = FinancialTextParser.extractTransactionsFromOcrObservations(
                    observations = verifiedObs1,
                    fallbackRawText = visionText1.text,
                    source = ExtractionSource.IMAGE_RECEIPT
                )

                // Step 4: Dark-mode / low-contrast fallback pass (inverts dark themes to crisp black-on-white)
                val avgLuminance = computeAverageLuminance(uprightBitmap)
                val shouldRunContrastPass = avgLuminance < 118 ||
                    visionText1.text.isBlank() ||
                    bestTransactions.isEmpty()

                if (shouldRunContrastPass) {
                    contrastBitmap = createHighContrastGrayscaleBitmap(
                        source = uprightBitmap,
                        invert = avgLuminance < 125
                    )
                    val visionText2 = com.google.android.gms.tasks.Tasks.await(
                        textRecognizer.process(InputImage.fromBitmap(contrastBitmap, 0))
                    )
                    val obs2 = extractOcrObservations(visionText2, contrastBitmap.width, contrastBitmap.height)
                    val verifiedObs2 = verifyTopAmountObservationWithCrop(contrastBitmap, obs2)
                    val tx2 = FinancialTextParser.extractTransactionsFromOcrObservations(
                        observations = verifiedObs2,
                        fallbackRawText = visionText2.text,
                        source = ExtractionSource.IMAGE_RECEIPT
                    )

                    if (shouldPreferSecondPass(bestObs, bestTransactions, verifiedObs2, tx2)) {
                        bestTransactions = tx2
                        bestRawText = if (verifiedObs2.isNotEmpty()) {
                            FinancialTextParser.reconstructVisualRows(verifiedObs2).joinToString("\n") { it.text }
                        } else {
                            visionText2.text
                        }
                    }
                }

                Log.d("DocumentExtraction", "OCR extracted ${bestRawText.length} chars, tx=${bestTransactions.size}")

                if (bestRawText.isBlank()) {
                    Log.w("DocumentExtraction", "OCR extracted blank text from image")
                    return@withContext OcrExtractionResult(
                        rawText = "",
                        transactions = emptyList(),
                        errorMessage = "No text was detected in this image. Please ensure the screenshot is clear."
                    )
                }

                OcrExtractionResult(
                    rawText = bestRawText,
                    transactions = bestTransactions,
                    errorMessage = null
                )
            } catch (t: Throwable) {
                Log.e("DocumentExtraction", "Error during OCR extraction from image", t)
                OcrExtractionResult(
                    errorMessage = "OCR Engine Error: ${t.localizedMessage ?: t.javaClass.simpleName}"
                )
            } finally {
                contrastBitmap?.recycle()
                uprightBitmap?.recycle()
                try { tempFile?.delete() } catch (_: Exception) {}
            }
        }
    }

    private fun extractOcrObservations(visionText: Text, imageWidth: Int, imageHeight: Int): List<OcrLineObservation> {
        val list = mutableListOf<OcrLineObservation>()
        for (block in visionText.textBlocks) {
            for (line in block.lines) {
                val box = line.boundingBox ?: continue
                val symbols = line.elements.flatMap { element ->
                    element.symbols.mapNotNull { sym ->
                        val sb = sym.boundingBox ?: return@mapNotNull null
                        OcrSymbolInfo(
                            text = sym.text,
                            left = sb.left,
                            top = sb.top,
                            right = sb.right,
                            bottom = sb.bottom,
                            confidence = sym.confidence
                        )
                    }
                }
                list.add(
                    OcrLineObservation(
                        text = line.text,
                        left = box.left,
                        top = box.top,
                        right = box.right,
                        bottom = box.bottom,
                        confidence = line.confidence,
                        imageWidth = imageWidth,
                        imageHeight = imageHeight,
                        symbols = symbols
                    )
                )
            }
        }
        return list
    }

    /**
     * Crops and upscales (2x-3.5x) the top candidate amount bounding box with local background normalization
     * and re-runs ML Kit to verify ₹ symbols and eliminate phantom leading digits (e.g. ₹57 -> ₹857).
     */
    private fun verifyTopAmountObservationWithCrop(
        bitmap: Bitmap,
        observations: List<OcrLineObservation>
    ): List<OcrLineObservation> {
        val topPair = FinancialTextParser.findTopAmountObservation(observations) ?: return observations
        val (targetObs, originalAmount) = topPair
        if (targetObs.width <= 0 || targetObs.height <= 0) return observations

        val padX = maxOf(28, (targetObs.height * 1.1f).toInt())
        val padY = maxOf(16, (targetObs.height * 0.65f).toInt())
        val cropRect = Rect(
            (targetObs.left - padX).coerceIn(0, bitmap.width - 1),
            (targetObs.top - padY).coerceIn(0, bitmap.height - 1),
            (targetObs.right + padX).coerceIn(1, bitmap.width),
            (targetObs.bottom + padY).coerceIn(1, bitmap.height)
        )
        if (cropRect.width() < 8 || cropRect.height() < 8) return observations

        var rawCrop: Bitmap? = null
        var normalizedCrop: Bitmap? = null
        return try {
            rawCrop = Bitmap.createBitmap(bitmap, cropRect.left, cropRect.top, cropRect.width(), cropRect.height())
            val borderLuminance = computeBorderLuminance(rawCrop)
            val scale = (180f / targetObs.height.toFloat()).coerceIn(2.0f, 3.5f)
            val scaledW = (rawCrop.width * scale).toInt().coerceIn(32, 1600)
            val scaledH = (rawCrop.height * scale).toInt().coerceIn(32, 700)

            val upscaled = Bitmap.createScaledBitmap(rawCrop, scaledW, scaledH, true)
            normalizedCrop = createHighContrastGrayscaleBitmap(upscaled, invert = borderLuminance < 130)
            if (upscaled !== normalizedCrop) upscaled.recycle()

            val cropVision = com.google.android.gms.tasks.Tasks.await(
                textRecognizer.process(InputImage.fromBitmap(normalizedCrop, 0))
            )
            val cropObs = extractOcrObservations(cropVision, normalizedCrop.width, normalizedCrop.height)
            val cropCandidate = FinancialTextParser.findTopAmountObservation(cropObs) ?: return observations
            val (cropLine, cropAmount) = cropCandidate

            val origIntStr = originalAmount.toLong().toString()
            val cropIntStr = cropAmount.toLong().toString()
            val cropHasCurrency = cropLine.text.contains("₹") ||
                cropLine.text.contains("rs", ignoreCase = true) ||
                cropLine.text.contains("inr", ignoreCase = true)

            val isLeadingGhostFix = origIntStr.length >= 3 &&
                origIntStr.length == cropIntStr.length + 1 &&
                origIntStr.endsWith(cropIntStr) &&
                (cropHasCurrency || cropLine.confidence >= targetObs.confidence)

            val origHasCurrency = targetObs.text.contains("₹") ||
                targetObs.text.contains("rs", ignoreCase = true) ||
                targetObs.text.contains("inr", ignoreCase = true)
            val isMissingCurrencyFix = !origHasCurrency && cropHasCurrency && cropAmount > 0.0

            if (isLeadingGhostFix || isMissingCurrencyFix) {
                val verifiedText = if (cropHasCurrency) {
                    cropLine.text
                } else {
                    "₹${formatAmountForVerification(cropAmount)}"
                }
                val replacedObs = targetObs.copy(
                    text = verifiedText,
                    confidence = maxOf(targetObs.confidence, cropLine.confidence),
                    symbols = emptyList() // Already verified via high-res crop
                )
                val updated = mutableListOf<OcrLineObservation>()
                var inserted = false
                for (obs in observations) {
                    val insideTargetBox = obs.left >= targetObs.left - 4 &&
                        obs.right <= targetObs.right + 4 &&
                        obs.top >= targetObs.top - 4 &&
                        obs.bottom <= targetObs.bottom + 4
                    val matchesTargetDigits = obs.text.replace(",", "").contains(origIntStr) ||
                        obs.text.trim() in setOf("₹", "?", "Rs", "Rs.", "INR")
                    if (obs === targetObs || (insideTargetBox && matchesTargetDigits)) {
                        if (!inserted) {
                            updated.add(replacedObs)
                            inserted = true
                        }
                    } else {
                        updated.add(obs)
                    }
                }
                if (!inserted) updated.add(replacedObs)
                updated
            } else {
                observations
            }
        } catch (t: Throwable) {
            Log.w("DocumentExtraction", "Hero crop verification skipped: ${t.message}")
            observations
        } finally {
            normalizedCrop?.recycle()
            rawCrop?.recycle()
        }
    }

    private fun shouldPreferSecondPass(
        obs1: List<OcrLineObservation>,
        tx1: List<ExtractedTransaction>,
        obs2: List<OcrLineObservation>,
        tx2: List<ExtractedTransaction>
    ): Boolean {
        if (tx2.isEmpty()) return false
        if (tx1.isEmpty()) return true

        val t1 = tx1.first()
        val t2 = tx2.first()

        // Prefer pass that reconciled a leading phantom digit (e.g. pass1=857 vs pass2=57)
        val s1 = t1.amount.toLong().toString()
        val s2 = t2.amount.toLong().toString()
        if (s1.length == s2.length + 1 && s1.endsWith(s2) && t2.rawText.contains("₹")) {
            return true
        }
        if (s2.length == s1.length + 1 && s2.endsWith(s1) && t1.rawText.contains("₹")) {
            return false
        }

        val genericNames = setOf("UPI Merchant", "PhonePe Payee", "Paytm Payee", "Google Pay Payee", "Unidentified Vendor")
        val m1Generic = t1.merchant in genericNames
        val m2Generic = t2.merchant in genericNames
        if (m1Generic && !m2Generic) return true
        if (!m1Generic && m2Generic) return false

        val conf1 = obs1.map { it.confidence }.filter { it > 0f }.average().let { if (it.isNaN()) 0.0 else it }
        val conf2 = obs2.map { it.confidence }.filter { it > 0f }.average().let { if (it.isNaN()) 0.0 else it }
        return conf2 > conf1 + 0.05
    }

    private fun formatAmountForVerification(amount: Double): String {
        return if (amount % 1.0 == 0.0) {
            amount.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", amount)
        }
    }

    private fun decodeUprightBitmap(filePath: String, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(filePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        val largest = maxOf(bounds.outWidth, bounds.outHeight)
        while (largest / sampleSize > maxDim) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(filePath, decodeOpts) ?: return null
        val rotation = getExifOrientationDegrees(filePath)
        if (rotation == 0) return decoded

        val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
        val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (rotated !== decoded) decoded.recycle()
        return rotated
    }

    private fun computeAverageLuminance(bitmap: Bitmap): Int {
        val cols = 24
        val rows = 24
        val stepX = maxOf(1, bitmap.width / cols)
        val stepY = maxOf(1, bitmap.height / rows)
        var sum = 0L
        var count = 0
        var y = stepY / 2
        while (y < bitmap.height) {
            var x = stepX / 2
            while (x < bitmap.width) {
                val pixel = bitmap.getPixel(x, y)
                val lum = (Color.red(pixel) * 299 + Color.green(pixel) * 587 + Color.blue(pixel) * 114) / 1000
                sum += lum
                count++
                x += stepX
            }
            y += stepY
        }
        return if (count == 0) 255 else (sum / count).toInt()
    }

    private fun computeBorderLuminance(bitmap: Bitmap): Int {
        var sum = 0L
        var count = 0
        val w = bitmap.width
        val h = bitmap.height
        val stepX = maxOf(1, w / 20)
        val stepY = maxOf(1, h / 12)
        var x = 0
        while (x < w) {
            for (y in listOf(0, minOf(2, h - 1), maxOf(0, h - 2))) {
                val p = bitmap.getPixel(x, y)
                sum += (Color.red(p) * 299 + Color.green(p) * 587 + Color.blue(p) * 114) / 1000
                count++
            }
            x += stepX
        }
        var y = 0
        while (y < h) {
            for (bx in listOf(0, maxOf(0, w - 2))) {
                val p = bitmap.getPixel(bx, y)
                sum += (Color.red(p) * 299 + Color.green(p) * 587 + Color.blue(p) * 114) / 1000
                count++
            }
            y += stepY
        }
        return if (count == 0) 255 else (sum / count).toInt()
    }

    private fun createHighContrastGrayscaleBitmap(source: Bitmap, invert: Boolean): Bitmap {
        val result = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val grayMatrix = ColorMatrix().apply { setSaturation(0f) }

        val contrast = 1.35f
        val translate = (-0.5f * contrast + 0.5f) * 255f
        val contrastMatrix = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        grayMatrix.postConcat(contrastMatrix)

        if (invert) {
            val invertMatrix = ColorMatrix(
                floatArrayOf(
                    -1f, 0f, 0f, 0f, 255f,
                    0f, -1f, 0f, 0f, 255f,
                    0f, 0f, -1f, 0f, 255f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            grayMatrix.postConcat(invertMatrix)
        }

        val paint = Paint().apply {
            colorFilter = ColorMatrixColorFilter(grayMatrix)
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return result
    }

    private fun getExifOrientationDegrees(filePath: String): Int {
        return try {
            val exif = ExifInterface(filePath)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } catch (_: Exception) {
            0
        }
    }

    /**
     * Extracts financial transactions from a PDF statement using PdfRenderer and ML Kit on-device OCR.
     * Copies the PDF stream to a seekable cache file first, resolving the "file descriptor not seekable" Android crash.
     */
    suspend fun extractFromPdf(context: Context, uri: Uri): List<ExtractedTransaction> {
        return extractFromPdfDetailed(context, uri).transactions
    }

    /**
     * Detailed PDF extraction returning raw text, spatial table-parsed transactions, and clear error messages
     * (e.g., password-protected PDFs or unreadable documents).
     */
    suspend fun extractFromPdfDetailed(context: Context, uri: Uri): OcrExtractionResult {
        return withContext(Dispatchers.IO) {
            var tempFile: File? = null
            var pfd: ParcelFileDescriptor? = null
            var pdfRenderer: PdfRenderer? = null
            try {
                tempFile = File.createTempFile("statement_", ".pdf", context.cacheDir)
                val inputStream = context.contentResolver.openInputStream(uri)
                    ?: return@withContext OcrExtractionResult(errorMessage = "Could not open PDF file from storage.")

                inputStream.use { input ->
                    tempFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }

                if (tempFile.length() == 0L) {
                    return@withContext OcrExtractionResult(errorMessage = "The selected PDF file is empty.")
                }

                pfd = ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
                pdfRenderer = PdfRenderer(pfd)
                if (pdfRenderer.pageCount <= 0) {
                    return@withContext OcrExtractionResult(errorMessage = "No pages found in this PDF document.")
                }

                val totalPages = minOf(pdfRenderer.pageCount, 15)
                val stringBuilder = StringBuilder()
                val pagesObservations = mutableListOf<List<OcrLineObservation>>()

                for (pageIndex in 0 until totalPages) {
                    val page = pdfRenderer.openPage(pageIndex)
                    var bitmap: Bitmap? = null
                    try {
                        val pageMax = maxOf(page.width, page.height).coerceAtLeast(1)
                        // Adaptive scale: crisp enough for small table text (~2000px longest side) without OOM
                        val scale = (2100f / pageMax.toFloat()).coerceIn(1.0f, 3.0f)
                        val width = (page.width * scale).toInt().coerceIn(1, 2600)
                        val height = (page.height * scale).toInt().coerceIn(1, 2600)
                        bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)

                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    } finally {
                        try { page.close() } catch (_: Exception) {}
                    }

                    val pageBitmap = bitmap ?: continue
                    try {
                        val image = InputImage.fromBitmap(pageBitmap, 0)
                        val visionText = com.google.android.gms.tasks.Tasks.await(textRecognizer.process(image))
                        val obs = extractOcrObservations(visionText, pageBitmap.width, pageBitmap.height)
                        pagesObservations.add(obs)

                        stringBuilder.append("\n--- PAGE ").append(pageIndex + 1).append(" ---\n")
                        if (obs.isNotEmpty()) {
                            stringBuilder.append(
                                FinancialTextParser.reconstructVisualRows(obs).joinToString("\n") { it.text }
                            )
                        } else {
                            stringBuilder.append(visionText.text)
                        }
                    } finally {
                        pageBitmap.recycle()
                    }
                }

                val fullText = stringBuilder.toString().trim()
                if (fullText.isBlank()) {
                    return@withContext OcrExtractionResult(
                        rawText = "",
                        transactions = emptyList(),
                        errorMessage = "No readable text was detected in this PDF."
                    )
                }

                val transactions = FinancialTextParser.extractTransactionsFromPdfObservations(
                    pagesObservations = pagesObservations,
                    fallbackFullText = fullText
                )
                Log.d("DocumentExtraction", "PDF extraction completed: pages=$totalPages, tx=${transactions.size}")

                OcrExtractionResult(
                    rawText = fullText,
                    transactions = transactions,
                    errorMessage = null
                )
            } catch (se: SecurityException) {
                Log.w("DocumentExtraction", "PDF is password-protected", se)
                OcrExtractionResult(
                    errorMessage = "This PDF is password-protected. Please unlock or save an unprotected copy first."
                )
            } catch (t: Throwable) {
                Log.e("DocumentExtraction", "Error during PDF extraction", t)
                OcrExtractionResult(
                    errorMessage = "PDF Error: ${t.localizedMessage ?: t.javaClass.simpleName}"
                )
            } finally {
                try { pdfRenderer?.close() } catch (_: Exception) {}
                try { pfd?.close() } catch (_: Exception) {}
                try { tempFile?.delete() } catch (_: Exception) {}
            }
        }
    }

    data class SmsScanResult(
        val transactions: List<ExtractedTransaction> = emptyList(),
        val totalMessagesScanned: Int = 0,
        val querySucceeded: Boolean = false,
        val errorMessage: String? = null
    )

    /**
     * Scans the user's SMS inbox for past transaction alerts (requires READ_SMS permission).
     * Optionally filters SMS by timestamp range (startDateMillis and endDateMillis).
     */
    suspend fun scanDeviceSmsInbox(
        context: Context,
        limit: Int = 200,
        startDateMillis: Long? = null,
        endDateMillis: Long? = null
    ): List<ExtractedTransaction> {
        return scanDeviceSmsInboxDetailed(context, limit, startDateMillis, endDateMillis).transactions
    }

    /**
     * Detailed SMS inbox scan that avoids OEM-rejected `LIMIT` clauses in `sortOrder`
     * (such as Xiaomi MIUI/HyperOS TelephonyProvider) and reports diagnostics cleanly.
     */
    suspend fun scanDeviceSmsInboxDetailed(
        context: Context,
        limit: Int = 200,
        startDateMillis: Long? = null,
        endDateMillis: Long? = null
    ): SmsScanResult {
        return withContext(Dispatchers.IO) {
            val results = mutableListOf<ExtractedTransaction>()
            val urisToTry = listOf(
                Telephony.Sms.Inbox.CONTENT_URI,
                Telephony.Sms.CONTENT_URI,
                Uri.parse("content://sms/inbox"),
                Uri.parse("content://sms")
            )

            // Construct selection query for date filtering
            var selection: String? = null
            var selectionArgs: Array<String>? = null
            if (startDateMillis != null && endDateMillis != null) {
                selection = "${Telephony.Sms.DATE} >= ? AND ${Telephony.Sms.DATE} <= ?"
                selectionArgs = arrayOf(startDateMillis.toString(), endDateMillis.toString())
            } else if (startDateMillis != null) {
                selection = "${Telephony.Sms.DATE} >= ?"
                selectionArgs = arrayOf(startDateMillis.toString())
            } else if (endDateMillis != null) {
                selection = "${Telephony.Sms.DATE} <= ?"
                selectionArgs = arrayOf(endDateMillis.toString())
            }

            var cursor: android.database.Cursor? = null
            var lastError: Throwable? = null
            for (u in urisToTry) {
                try {
                    val projection = arrayOf(
                        Telephony.Sms.ADDRESS,
                        Telephony.Sms.BODY,
                        Telephony.Sms.DATE
                    )
                    // Never embed LIMIT inside sortOrder; strict OEM TelephonyProviders (e.g. MIUI/HyperOS) throw and reject the query.
                    cursor = context.contentResolver.query(
                        u,
                        projection,
                        selection,
                        selectionArgs,
                        "${Telephony.Sms.DATE} DESC"
                    )
                    if (cursor != null) break
                } catch (t: Throwable) {
                    lastError = t
                    Log.w("DocumentExtraction", "SMS query failed for $u: ${t.message}")
                }
            }

            if (cursor == null) {
                return@withContext SmsScanResult(
                    transactions = emptyList(),
                    totalMessagesScanned = 0,
                    querySucceeded = false,
                    errorMessage = lastError?.localizedMessage ?: "Unable to access SMS inbox."
                )
            }

            var scannedRows = 0
            val maxRowsToScan = if (startDateMillis != null || endDateMillis != null) {
                maxOf(limit * 5, 2000)
            } else {
                maxOf(limit * 3, 600)
            }

            cursor.use {
                val addressIndex = it.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyIndex = it.getColumnIndex(Telephony.Sms.BODY)
                val dateIndex = it.getColumnIndex(Telephony.Sms.DATE)

                while (it.moveToNext() && scannedRows < maxRowsToScan && results.size < limit) {
                    scannedRows++
                    val address = if (addressIndex >= 0) it.getString(addressIndex) ?: "Bank" else "Bank"
                    val body = if (bodyIndex >= 0) it.getString(bodyIndex) ?: continue else continue
                    val smsTimestamp = if (dateIndex >= 0) it.getLong(dateIndex) else null

                    val parsed = FinancialTextParser.parseSms(address, body, smsTimestamp)
                    if (parsed != null) {
                        if (results.none { r -> r.amount == parsed.amount && r.merchant == parsed.merchant && r.date == parsed.date }) {
                            results.add(parsed)
                        }
                    }
                }
            }

            Log.d("DocumentExtraction", "SMS scan completed: scanned=$scannedRows, extracted=${results.size}")
            SmsScanResult(
                transactions = results,
                totalMessagesScanned = scannedRows,
                querySucceeded = true,
                errorMessage = null
            )
        }
    }
}
