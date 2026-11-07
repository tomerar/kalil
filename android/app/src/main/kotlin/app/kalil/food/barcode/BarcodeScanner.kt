package app.kalil.food.barcode

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/** On-device barcode reading (ML Kit bundled model, offline) from a still photo (no CameraX). */
@Singleton
class BarcodeScanner
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) {
        private val client by lazy {
            BarcodeScanning.getClient(
                BarcodeScannerOptions.Builder()
                    .setBarcodeFormats(
                        Barcode.FORMAT_EAN_13,
                        Barcode.FORMAT_EAN_8,
                        Barcode.FORMAT_UPC_A,
                        Barcode.FORMAT_UPC_E,
                    )
                    .build(),
            )
        }

        /** The first product barcode in the photo, or null. */
        suspend fun read(photo: File): String? {
            val image = runCatching { InputImage.fromFilePath(context, Uri.fromFile(photo)) }.getOrNull() ?: return null
            return suspendCancellableCoroutine { cont ->
                client.process(image)
                    .addOnSuccessListener { codes -> cont.resume(codes.firstNotNullOfOrNull { it.rawValue }) }
                    .addOnFailureListener { cont.resume(null) }
            }
        }
    }
