package com.example.mlogger.services

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.Telephony
import com.example.mlogger.data.ExtractedTransaction
import com.example.mlogger.data.ExtractionSource
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import android.media.ExifInterface
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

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
     */
    suspend fun extractFromImageDetailed(context: Context, uri: Uri): OcrExtractionResult {
        return withContext(Dispatchers.IO) {
            var tempFile: File? = null
            var bitmap: Bitmap? = null
            try {
                // Step 1: Securely copy stream to seekable cache file to handle SAF content URIs from any gallery / picker
                tempFile = File.createTempFile("ocr_input_", ".jpg", context.cacheDir)
                val inputStream = context.contentResolver.openInputStream(uri)
                    ?: return@withContext OcrExtractionResult(errorMessage = "Could not open image file from storage.")

                inputStream.use { input ->
                    tempFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }

                // Step 2: Create InputImage using local file URI, with fallback to decoded bitmap
                val image = try {
                    InputImage.fromFilePath(context, Uri.fromFile(tempFile))
                } catch (e: Exception) {
                    Log.w("DocumentExtraction", "InputImage.fromFilePath failed, decoding bitmap fallback", e)
                    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(tempFile.absolutePath, options)
                    var sampleSize = 1
                    val maxDim = maxOf(options.outWidth, options.outHeight)
                    while (maxDim / sampleSize > 2560) {
                        sampleSize *= 2
                    }
                    val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                    bitmap = BitmapFactory.decodeFile(tempFile.absolutePath, decodeOptions)
                    if (bitmap != null) {
                        val rotation = getExifOrientationDegrees(tempFile.absolutePath)
                        InputImage.fromBitmap(bitmap, rotation)
                    } else null
                }

                if (image == null) {
                    Log.e("DocumentExtraction", "Unable to create InputImage from URI: $uri")
                    return@withContext OcrExtractionResult(errorMessage = "Failed to load and decode image.")
                }

                // Step 3: Run on-device ML Kit Text Recognition
                val visionText = com.google.android.gms.tasks.Tasks.await(textRecognizer.process(image))
                val rawText = visionText.text
                Log.d("DocumentExtraction", "OCR extracted ${rawText.length} characters:\n$rawText")

                if (rawText.isBlank()) {
                    Log.w("DocumentExtraction", "OCR extracted blank text from image")
                    return@withContext OcrExtractionResult(
                        rawText = "",
                        transactions = emptyList(),
                        errorMessage = "No text was detected in this image. Please ensure the screenshot is clear."
                    )
                }

                val transactions = FinancialTextParser.extractTransactionsFromText(rawText, ExtractionSource.IMAGE_RECEIPT)
                OcrExtractionResult(
                    rawText = rawText,
                    transactions = transactions,
                    errorMessage = null
                )
            } catch (t: Throwable) {
                Log.e("DocumentExtraction", "Error during OCR extraction from image", t)
                OcrExtractionResult(
                    errorMessage = "OCR Engine Error: ${t.localizedMessage ?: t.javaClass.simpleName}"
                )
             } finally {
                bitmap?.recycle()
                try { tempFile?.delete() } catch (_: Exception) {}
            }
        }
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
        return withContext(Dispatchers.IO) {
            val allExtracted = mutableListOf<ExtractedTransaction>()
            var tempFile: File? = null
            var pfd: ParcelFileDescriptor? = null
            var pdfRenderer: PdfRenderer? = null
            try {
                tempFile = File.createTempFile("statement_", ".pdf", context.cacheDir)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    tempFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                } ?: return@withContext emptyList()

                pfd = ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
                pdfRenderer = PdfRenderer(pfd)
                val totalPages = minOf(pdfRenderer.pageCount, 10)

                val stringBuilder = StringBuilder()

                for (pageIndex in 0 until totalPages) {
                    val page = pdfRenderer.openPage(pageIndex)
                    // Render page at 2x resolution for high-accuracy financial OCR
                    val width = (page.width * 2f).toInt().coerceAtLeast(1)
                    val height = (page.height * 2f).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()

                    val image = InputImage.fromBitmap(bitmap, 0)
                    val visionText = com.google.android.gms.tasks.Tasks.await(textRecognizer.process(image))
                    stringBuilder.append("\n--- PAGE ").append(pageIndex + 1).append(" ---\n")
                    stringBuilder.append(visionText.text)
                    bitmap.recycle()
                }

                val fullText = stringBuilder.toString()
                allExtracted.addAll(FinancialTextParser.extractTransactionsFromText(fullText, ExtractionSource.PDF_STATEMENT))
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                try { pdfRenderer?.close() } catch (_: Exception) {}
                try { pfd?.close() } catch (_: Exception) {}
                try { tempFile?.delete() } catch (_: Exception) {}
            }
            allExtracted
        }
    }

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
            for (u in urisToTry) {
                try {
                    val projection = arrayOf(
                        Telephony.Sms.ADDRESS,
                        Telephony.Sms.BODY,
                        Telephony.Sms.DATE
                    )
                    cursor = context.contentResolver.query(
                        u,
                        projection,
                        selection,
                        selectionArgs,
                        "${Telephony.Sms.DATE} DESC LIMIT $limit"
                    )
                    if (cursor != null) break
                } catch (_: Exception) {}
            }

            cursor?.use {
                val addressIndex = it.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyIndex = it.getColumnIndex(Telephony.Sms.BODY)
                val dateIndex = it.getColumnIndex(Telephony.Sms.DATE)

                while (it.moveToNext()) {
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
            results
        }
    }
}
