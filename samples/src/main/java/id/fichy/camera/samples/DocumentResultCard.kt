package id.fichy.camera.samples

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp

internal data class DocumentResult(val bitmap: Bitmap) {
    val label: String
        get() = "Hasil ${bitmap.width}x${bitmap.height} rasio ${"%.2f".format(bitmap.height.toFloat() / bitmap.width)}"
}

@Composable
internal fun DocumentResultCard(result: DocumentResult, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.clickable(onClick = onDismiss).padding(8.dp)) {
        Image(
            bitmap = result.bitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.width(140.dp),
        )
        Text(result.label, style = MaterialTheme.typography.labelSmall)
    }
}
