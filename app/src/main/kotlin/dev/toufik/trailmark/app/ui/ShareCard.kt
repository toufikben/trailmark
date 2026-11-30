package dev.toufik.trailmark.app.ui

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import dev.toufik.trailmark.app.Lang
import dev.toufik.trailmark.app.Palette
import dev.toufik.trailmark.app.extraText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Play Store listing URL; the QR code and copy button both point here. */
const val STORE_URL = "https://play.google.com/store/apps/details?id=dev.toufik.trailmark"

private fun qrBitmap(content: String, size: Int): Bitmap {
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size)
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    for (x in 0 until size) {
        for (y in 0 until size) {
            bmp.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
        }
    }
    return bmp
}

/** Share card: QR code of the store link plus a copyable link, in settings. */
@Composable
fun ShareAppCard(lang: Lang) {
    val qr = remember(STORE_URL) { qrBitmap(STORE_URL, 512) }
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }

    Surface(
        color = Palette.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    bitmap = qr.asImageBitmap(),
                    contentDescription = extraText(lang, "shareApp"),
                    modifier = Modifier
                        .size(92.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(androidx.compose.ui.graphics.Color.White)
                        .padding(6.dp),
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(extraText(lang, "shareApp"), color = Palette.text, fontSize = 15.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        extraText(lang, "shareAppHint"),
                        color = Palette.textSecondary,
                        fontSize = 12.sp,
                    )
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        onClick = {
                            clipboard.setText(AnnotatedString(STORE_URL))
                            copied = true
                            scope.launch {
                                delay(2000)
                                copied = false
                            }
                        },
                        color = Palette.accent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(
                            if (copied) extraText(lang, "linkCopied") else extraText(lang, "copyLink"),
                            color = Palette.accent,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                STORE_URL,
                color = Palette.textSecondary,
                fontSize = 10.sp,
                maxLines = 1,
            )
        }
    }
}
