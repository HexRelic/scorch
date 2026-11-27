package io.github.hexrelic.scorch.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.hexrelic.scorch.util.Thumbnails
import java.io.File

/**
 * Shows an image preview where one is available, falling back to the file kind's icon.
 *
 * Decoding is keyed on path, mtime and size, so a file rewritten in place gets a fresh preview
 * rather than a stale cached one.
 */
@Composable
fun FilePreview(
    file: File,
    enabled: Boolean,
    sizeDp: Int = 40,
) {
    val shape = RoundedCornerShape((sizeDp / 3).dp)
    val targetPx = with(LocalDensity.current) { (sizeDp * 2).dp.roundToPx() }
    val isImage = enabled && Thumbnails.isImage(file)

    val bitmap by produceState<Bitmap?>(
        initialValue = null,
        file.absolutePath,
        file.lastModified(),
        file.length(),
        isImage,
        targetPx,
    ) {
        value = if (isImage) Thumbnails.load(file, targetPx) else null
    }

    val preview = bitmap
    if (preview == null) {
        FileKindBadge(name = file.name, size = sizeDp)
        return
    }

    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            bitmap = preview.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
