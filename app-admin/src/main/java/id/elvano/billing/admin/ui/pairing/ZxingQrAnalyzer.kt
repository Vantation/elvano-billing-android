package id.elvano.billing.admin.ui.pairing

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.BarcodeFormat

class ZxingQrAnalyzer(private val onResult: (String) -> Unit) : ImageAnalysis.Analyzer {
    private val reader = MultiFormatReader().apply {
        setHints(mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE), DecodeHintType.TRY_HARDER to true))
    }
    @Volatile private var lastValue: String? = null

    override fun analyze(imageProxy: ImageProxy) {
        try {
            val plane = imageProxy.planes.firstOrNull() ?: return
            val width = imageProxy.width
            val height = imageProxy.height
            val output = ByteArray(width * height)
            val buffer = plane.buffer.duplicate()
            val rowStride = plane.rowStride
            val pixelStride = plane.pixelStride
            for (row in 0 until height) {
                for (column in 0 until width) {
                    val sourceIndex = row * rowStride + column * pixelStride
                    if (sourceIndex < buffer.limit()) output[row * width + column] = buffer.get(sourceIndex)
                }
            }
            val source = PlanarYUVLuminanceSource(output, width, height, 0, 0, width, height, false)
            val value = try {
                reader.decodeWithState(BinaryBitmap(HybridBinarizer(source))).text
            } catch (_: NotFoundException) {
                null
            }
            if (!value.isNullOrBlank() && value != lastValue) {
                lastValue = value
                onResult(value)
            }
        } finally {
            imageProxy.close()
        }
    }
}
