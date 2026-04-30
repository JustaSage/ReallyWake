package com.justasage.reallywake.ui.qr

import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanIntentResult
import com.journeyapps.barcodescanner.ScanOptions

/** Wrappers around the ZXing scanner so the call site stays Compose-friendly. */

fun qrScanContract(): ScanContract = ScanContract()

fun qrScanOptions(prompt: String): ScanOptions = ScanOptions().apply {
    setDesiredBarcodeFormats(ScanOptions.QR_CODE)
    setPrompt(prompt)
    setBeepEnabled(false)
    setOrientationLocked(false)
    setBarcodeImageEnabled(false)
}

/** Re-export so callers don't need to import com.journeyapps directly. */
typealias QrScanResult = ScanIntentResult
