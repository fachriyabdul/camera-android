package id.fichy.camera.samples

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

data class CapturedFile(val file: File) {
    val isVideo: Boolean
        get() = file.extension.equals("mp4", ignoreCase = true)
}

private fun listCapturedFiles(context: Context): List<CapturedFile> =
    File(context.cacheDir, "camera")
        .listFiles { f -> f.isFile && (f.extension == "jpg" || f.extension == "mp4") }
        .orEmpty()
        .sortedByDescending { it.lastModified() }
        .map(::CapturedFile)

private fun decodeSampled(file: File, maxEdge: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxEdge) sample *= 2
    return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
}

private fun videoFrame(file: File, maxEdge: Int): Bitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(file.path)
        val frame = retriever.getFrameAtTime(0) ?: return null
        val scale = maxEdge.toFloat() / max(frame.width, frame.height)
        if (scale >= 1f) frame else Bitmap.createScaledBitmap(
            frame,
            (frame.width * scale).toInt(),
            (frame.height * scale).toInt(),
            true,
        )
    } catch (_: Exception) {
        null
    } finally {
        retriever.release()
    }
}

private fun loadBitmap(item: CapturedFile, maxEdge: Int): Bitmap? =
    if (item.isVideo) videoFrame(item.file, maxEdge) else decodeSampled(item.file, maxEdge)

private fun describe(item: CapturedFile): String {
    val sizeKb = item.file.length() / 1024
    if (!item.isVideo) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(item.file.path, bounds)
        return "${bounds.outWidth}x${bounds.outHeight} · $sizeKb KB"
    }
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(item.file.path)
        val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
        val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
        val seconds = (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L) / 1000.0
        "${width}x${height} · ${"%.1f".format(seconds)} s · $sizeKb KB"
    } catch (_: Exception) {
        "$sizeKb KB"
    } finally {
        retriever.release()
    }
}

@Composable
fun GalleryScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var items by remember { mutableStateOf<List<CapturedFile>>(emptyList()) }
    var selected by remember { mutableStateOf<CapturedFile?>(null) }

    LaunchedEffect(Unit) {
        items = withContext(Dispatchers.IO) { listCapturedFiles(context) }
    }

    BackHandler { if (selected != null) selected = null else onBack() }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(onClick = onBack) { Text("Kembali") }
                Text("Galeri (${items.size})", style = MaterialTheme.typography.titleMedium)
            }
            if (items.isEmpty()) {
                Text("Belum ada foto atau video", modifier = Modifier.padding(16.dp))
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(110.dp),
                contentPadding = PaddingValues(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(items, key = { it.file.path }) { item ->
                    Thumbnail(item, Modifier.aspectRatio(1f).clickable { selected = item })
                }
            }
        }

        selected?.let { item ->
            MediaViewer(
                item = item,
                onClose = { selected = null },
                onDelete = {
                    item.file.delete()
                    items = items - item
                    selected = null
                },
            )
        }
    }
}

@Composable
private fun Thumbnail(item: CapturedFile, modifier: Modifier) {
    val bitmap by produceState<Bitmap?>(null, item.file) {
        value = withContext(Dispatchers.IO) { loadBitmap(item, 256) }
    }
    Box(modifier.background(Color.DarkGray)) {
        bitmap?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = item.file.name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
        if (item.isVideo) {
            Text("▶", color = Color.White, modifier = Modifier.align(Alignment.Center))
        }
    }
}

@Composable
private fun MediaViewer(item: CapturedFile, onClose: () -> Unit, onDelete: () -> Unit) {
    val info by produceState("", item.file) {
        value = withContext(Dispatchers.IO) { describe(item) }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (item.isVideo) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setVideoURI(Uri.fromFile(item.file))
                        setMediaController(MediaController(ctx).also { it.setAnchorView(this) })
                        setOnPreparedListener { start() }
                    }
                },
                onRelease = { it.stopPlayback() },
            )
        } else {
            val bitmap by produceState<Bitmap?>(null, item.file) {
                value = withContext(Dispatchers.IO) { decodeSampled(item.file, 2048) }
            }
            bitmap?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = item.file.name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = onClose) { Text("Tutup", color = Color.White) }
            TextButton(onClick = onDelete) { Text("Hapus", color = Color.White) }
        }
        Text(
            text = item.file.name + "\n" + info,
            color = Color.White,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .background(Color.Black.copy(alpha = 0.5f))
                .padding(8.dp),
        )
    }
}
