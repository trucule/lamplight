package com.etducky.lamplight.ui

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.etducky.lamplight.data.PhoneLink
import com.google.zxing.BarcodeFormat
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter

/**
 * Shows where to point a phone so it can type or speak a search into this television. The page
 * is served only while this is on screen. Back closes it.
 */
@Composable
fun PhoneSearch(onText: (String) -> Unit, onDismiss: () -> Unit) {
    val latest by rememberUpdatedState(onText)
    val link = remember {
        val main = Handler(Looper.getMainLooper())
        runCatching { PhoneLink { text -> main.post { latest(text) } } }.getOrNull()
    }
    DisposableEffect(link) { onDispose { link?.close() } }
    Dialog(onDismissRequest = onDismiss) {
        FreshFocus {
            Surface(Modifier.width(520.dp), shape = CARD_SHAPE) {
                Column(
                    modifier = Modifier.padding(32.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Search from your phone", style = MaterialTheme.typography.headlineSmall)
                    PhoneAddress(link?.url)
                    PillButton(onClick = onDismiss, modifier = Modifier.initialFocus()) { Text("Done") }
                }
            }
        }
    }
}

@Composable
private fun PhoneAddress(url: String?) {
    if (url == null) {
        Text("This TV is not on a home network, so a phone cannot reach it.", color = Mist)
        return
    }
    QrCode(url)
    Text(url)
    Text(
        "Scan the code or type the address on a phone that is on the same Wi-Fi. " +
            "Then type, or use the microphone on the phone's keyboard. The search here follows along.",
        color = Mist,
    )
}

/** Dark squares on a light tile, with the quiet border scanners need. */
@Composable
private fun QrCode(text: String) {
    val squares = remember(text) { QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0) }
    Canvas(Modifier.size(220.dp).background(Paper).padding(12.dp)) {
        val step = size.width / squares.width
        darkSquares(squares).forEach { (x, y) ->
            drawRect(Ink, Offset(x * step, y * step), Size(step, step))
        }
    }
}

private fun darkSquares(squares: BitMatrix): List<Pair<Int, Int>> =
    (0 until squares.height).flatMap { y -> (0 until squares.width).filter { x -> squares[x, y] }.map { x -> x to y } }
