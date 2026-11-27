package io.github.hexrelic.scorch.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.hexrelic.scorch.ui.icons.ScorchIcons
import io.github.hexrelic.scorch.util.FileKind

val FileKind.icon: ImageVector
    get() = when (this) {
        FileKind.IMAGE -> ScorchIcons.Image
        FileKind.VIDEO -> ScorchIcons.Video
        FileKind.AUDIO -> ScorchIcons.Audio
        FileKind.PDF -> ScorchIcons.Pdf
        FileKind.DOCUMENT -> ScorchIcons.Document
        FileKind.SPREADSHEET -> ScorchIcons.Spreadsheet
        FileKind.PRESENTATION -> ScorchIcons.Presentation
        FileKind.TEXT -> ScorchIcons.TextLines
        FileKind.CODE -> ScorchIcons.Code
        FileKind.DATA -> ScorchIcons.Data
        FileKind.ARCHIVE -> ScorchIcons.Archive
        FileKind.APK -> ScorchIcons.App
        FileKind.EBOOK -> ScorchIcons.Book
        FileKind.DATABASE -> ScorchIcons.Database
        FileKind.KEY -> ScorchIcons.Key
        FileKind.DISK_IMAGE -> ScorchIcons.Disc
        FileKind.FONT -> ScorchIcons.Font
        FileKind.OTHER -> ScorchIcons.File
    }

/**
 * Fixed hues rather than theme roles: there are more kinds than Material colour roles, and a
 * PDF should look like a PDF in every palette. Mid-tone values read on dark and light surfaces.
 */
@Composable
fun FileKind.tint(): Color = when (this) {
    FileKind.IMAGE -> Color(0xFFA371F7)
    FileKind.VIDEO -> Color(0xFFDB61A2)
    FileKind.AUDIO -> Color(0xFF26A69A)
    FileKind.PDF -> Color(0xFFE5534B)
    FileKind.DOCUMENT -> Color(0xFF4C8DF6)
    FileKind.SPREADSHEET -> Color(0xFF3FA455)
    FileKind.PRESENTATION -> Color(0xFFE8833A)
    FileKind.TEXT -> MaterialTheme.colorScheme.onSurfaceVariant
    FileKind.CODE -> Color(0xFF2FA9B5)
    FileKind.DATA -> Color(0xFFC9A227)
    FileKind.ARCHIVE -> Color(0xFFB7791F)
    FileKind.APK -> Color(0xFF7CB342)
    FileKind.EBOOK -> Color(0xFFA1785C)
    FileKind.DATABASE -> Color(0xFF6E7BF2)
    FileKind.KEY -> Color(0xFFD4A72C)
    FileKind.DISK_IMAGE -> Color(0xFF8B949E)
    FileKind.FONT -> Color(0xFFB083F0)
    FileKind.OTHER -> MaterialTheme.colorScheme.onSurfaceVariant
}

/** Icon for a file: a glyph for its kind, tinted, with the extension written underneath. */
@Composable
fun FileKindBadge(name: String, size: Int = 40) {
    val kind = FileKind.of(name)
    val tint = kind.tint()
    val label = FileKind.badgeLabel(name)
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(RoundedCornerShape((size / 3).dp))
            .background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        if (label == null || size < 28) {
            Icon(kind.icon, contentDescription = null, tint = tint, modifier = Modifier.size((size * 0.55).dp))
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(kind.icon, contentDescription = null, tint = tint, modifier = Modifier.size((size * 0.44).dp))
                Text(
                    label,
                    color = tint,
                    fontSize = (size * 0.2).coerceAtMost(10.0).sp,
                    lineHeight = (size * 0.22).coerceAtMost(11.0).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}
