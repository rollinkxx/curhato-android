package dev.rollink.curhato.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.provider.MediaStore
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

/** Full-screen viewer with pinch zoom, double-tap zoom, paging and a share/save bar. */
@Composable
fun ImageViewer(urls: List<String>, startIndex: Int, onClose: () -> Unit) {
    if (urls.isEmpty()) return
    val context = LocalContext.current
    val pager = rememberPagerState(initialPage = startIndex.coerceIn(0, urls.lastIndex)) { urls.size }

    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.96f))) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
            val (bitmap, failed) = rememberImageBitmap(urls[page])
            when {
                bitmap != null -> ZoomableImage(bitmap, onSwipeDown = onClose)
                failed -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Gambar tidak bisa dimuat", color = MistFaint, fontSize = 13.sp)
                }
                else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = AuroraTeal, strokeWidth = 2.dp)
                }
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AuroraIconButton(Icons.Outlined.Close, "Tutup", onClose, tint = Color.White)
            Spacer(Modifier.weight(1f))
            if (urls.size > 1) {
                Text(
                    "${pager.currentPage + 1}/${urls.size}",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.width(8.dp))
            }
            AuroraIconButton(
                Icons.Outlined.Share,
                "Bagikan",
                {
                    ImageLoader.cached(urls[pager.currentPage])?.let { shareImage(context, it) }
                },
                tint = Color.White,
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                AuroraIconButton(
                    Icons.Outlined.Download,
                    "Simpan",
                    {
                        ImageLoader.cached(urls[pager.currentPage])?.let { saveImage(context, it) }
                    },
                    tint = Color.White,
                )
            }
        }
    }
}

@Composable
private fun ZoomableImage(bitmap: Bitmap, onSwipeDown: () -> Unit) {
    var scale by remember(bitmap) { mutableFloatStateOf(1f) }
    var offset by remember(bitmap) { mutableStateOf(Offset.Zero) }
    var drag by remember(bitmap) { mutableFloatStateOf(0f) }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(bitmap) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(1f, 6f)
                    offset = if (scale > 1.01f) offset + pan else Offset.Zero
                    if (scale <= 1.01f) drag = 0f
                }
            }
            .pointerInput(bitmap) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.01f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                        }
                    },
                )
            }
            .pointerInput(bitmap) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (abs(drag) > 140f) onSwipeDown()
                        drag = 0f
                    },
                    onDragCancel = { drag = 0f },
                ) { change, amount ->
                    if (scale <= 1.01f) {
                        change.consume()
                        drag += amount
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "Lampiran gambar",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y + drag * 0.6f,
                    alpha = (1f - (abs(drag) / 1200f)).coerceIn(0.4f, 1f),
                ),
        )
    }
}

private fun shareImage(context: Context, bitmap: Bitmap) {
    runCatching {
        val dir = File(context.cacheDir, "curhato-share").apply { mkdirs() }
        val file = File(dir, "curhato-${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Bagikan gambar"))
    }
}

private fun saveImage(context: Context, bitmap: Bitmap) {
    runCatching {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "curhato-${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Curhato")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return
        resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
    }
}
