package io.github.hexrelic.scorch.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Hand-built 24dp vector set.
 *
 * Deliberately not pulling in androidx.compose.material:material-icons-extended: it adds
 * several thousand unused vectors to the DEX and its packaging has changed across Compose
 * releases. These are drawn from primitives so the icon set has no external dependency and no
 * licensing question attached.
 */
private fun filled(name: String, block: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black), pathBuilder = block)
    }.build()

private fun stroked(name: String, width: Float = 2f, block: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block,
        )
    }.build()

object ScorchIcons {

    val Folder: ImageVector = filled("folder") {
        moveTo(3f, 6f); lineTo(9.5f, 6f); lineTo(11.5f, 8.5f); lineTo(21f, 8.5f)
        lineTo(21f, 19f); lineTo(3f, 19f); close()
    }

    val File: ImageVector = filled("file") {
        moveTo(6f, 3f); lineTo(14f, 3f); lineTo(19f, 8f); lineTo(19f, 21f); lineTo(6f, 21f); close()
        moveTo(14.6f, 3.8f); lineTo(14.6f, 7.6f); lineTo(18.4f, 7.6f); close()
    }

    val Back: ImageVector = stroked("back") {
        moveTo(15f, 5f); lineTo(8f, 12f); lineTo(15f, 19f)
    }

    val Up: ImageVector = stroked("up") {
        moveTo(12f, 19f); lineTo(12f, 6f)
        moveTo(6f, 12f); lineTo(12f, 6f); lineTo(18f, 12f)
    }

    val Close: ImageVector = stroked("close") {
        moveTo(6f, 6f); lineTo(18f, 18f)
        moveTo(18f, 6f); lineTo(6f, 18f)
    }

    val Check: ImageVector = stroked("check", 2.4f) {
        moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 6.5f)
    }

    val More: ImageVector = filled("more") {
        moveTo(12f, 4f); arcToRelative(2f, 2f, 0f, true, true, 0f, 4f)
        arcToRelative(2f, 2f, 0f, true, true, 0f, -4f); close()
        moveTo(12f, 10f); arcToRelative(2f, 2f, 0f, true, true, 0f, 4f)
        arcToRelative(2f, 2f, 0f, true, true, 0f, -4f); close()
        moveTo(12f, 16f); arcToRelative(2f, 2f, 0f, true, true, 0f, 4f)
        arcToRelative(2f, 2f, 0f, true, true, 0f, -4f); close()
    }

    val Settings: ImageVector = stroked("settings") {
        moveTo(12f, 8.6f); arcToRelative(3.4f, 3.4f, 0f, true, true, 0f, 6.8f)
        arcToRelative(3.4f, 3.4f, 0f, true, true, 0f, -6.8f); close()
        moveTo(12f, 2.6f); lineTo(12f, 5.4f)
        moveTo(12f, 18.6f); lineTo(12f, 21.4f)
        moveTo(2.6f, 12f); lineTo(5.4f, 12f)
        moveTo(18.6f, 12f); lineTo(21.4f, 12f)
        moveTo(5.4f, 5.4f); lineTo(7.4f, 7.4f)
        moveTo(16.6f, 16.6f); lineTo(18.6f, 18.6f)
        moveTo(18.6f, 5.4f); lineTo(16.6f, 7.4f)
        moveTo(7.4f, 16.6f); lineTo(5.4f, 18.6f)
    }

    val Flame: ImageVector = filled("flame") {
        moveTo(12f, 2.5f)
        curveTo(15.6f, 7.4f, 19f, 10.4f, 19f, 14.6f)
        curveTo(19f, 18.4f, 15.9f, 21.5f, 12f, 21.5f)
        curveTo(8.1f, 21.5f, 5f, 18.4f, 5f, 14.6f)
        curveTo(5f, 10.4f, 8.4f, 7.4f, 12f, 2.5f)
        close()
    }

    val Shield: ImageVector = stroked("shield") {
        moveTo(12f, 2.8f); lineTo(20f, 5.8f); lineTo(20f, 11.5f)
        curveTo(20f, 16.4f, 16.6f, 19.9f, 12f, 21.4f)
        curveTo(7.4f, 19.9f, 4f, 16.4f, 4f, 11.5f)
        lineTo(4f, 5.8f); close()
    }

    val Fingerprint: ImageVector = stroked("fingerprint", 1.7f) {
        moveTo(12f, 6.2f); arcToRelative(5.8f, 5.8f, 0f, true, true, 0f, 11.6f)
        arcToRelative(5.8f, 5.8f, 0f, true, true, 0f, -11.6f); close()
        moveTo(12f, 9.6f); arcToRelative(2.4f, 2.4f, 0f, true, true, 0f, 4.8f)
        arcToRelative(2.4f, 2.4f, 0f, true, true, 0f, -4.8f); close()
        moveTo(3.5f, 8.4f); curveTo(5.4f, 4.9f, 8.5f, 3f, 12f, 3f)
        curveTo(15.5f, 3f, 18.6f, 4.9f, 20.5f, 8.4f)
    }

    val Info: ImageVector = stroked("info") {
        moveTo(12f, 3.2f); arcToRelative(8.8f, 8.8f, 0f, true, true, 0f, 17.6f)
        arcToRelative(8.8f, 8.8f, 0f, true, true, 0f, -17.6f); close()
        moveTo(12f, 11f); lineTo(12f, 16.4f)
        moveTo(12f, 7.6f); lineTo(12f, 8.4f)
    }

    val Storage: ImageVector = stroked("storage") {
        moveTo(4.5f, 6.5f); lineTo(19.5f, 6.5f); lineTo(19.5f, 17.5f); lineTo(4.5f, 17.5f); close()
        moveTo(7.5f, 10f); lineTo(16.5f, 10f)
        moveTo(7.5f, 14f); lineTo(13f, 14f)
    }

    val Image: ImageVector = stroked("image") {
        moveTo(3.5f, 4.5f); lineTo(20.5f, 4.5f); lineTo(20.5f, 19.5f); lineTo(3.5f, 19.5f); close()
        moveTo(4f, 16f); lineTo(9f, 11f); lineTo(14f, 16f); lineTo(17f, 13f); lineTo(20f, 16f)
        moveTo(8f, 8.6f); lineTo(8.2f, 8.6f)
    }

    val Sort: ImageVector = stroked("sort") {
        moveTo(4f, 7f); lineTo(20f, 7f)
        moveTo(4f, 12f); lineTo(15f, 12f)
        moveTo(4f, 17f); lineTo(10f, 17f)
    }

    val Refresh: ImageVector = stroked("refresh") {
        moveTo(20f, 12f); arcToRelative(8f, 8f, 0f, true, true, -2.4f, -5.7f)
        moveTo(20f, 4.5f); lineTo(20f, 8.5f); lineTo(16f, 8.5f)
    }

    val SelectAll: ImageVector = stroked("select_all") {
        moveTo(5f, 5f); lineTo(19f, 5f); lineTo(19f, 19f); lineTo(5f, 19f); close()
        moveTo(8.5f, 12f); lineTo(11f, 14.5f); lineTo(15.5f, 9.5f)
    }

    val Chevron: ImageVector = stroked("chevron", 1.8f) {
        moveTo(9.5f, 6f); lineTo(15.5f, 12f); lineTo(9.5f, 18f)
    }

    val Warning: ImageVector = stroked("warning") {
        moveTo(12f, 3.6f); lineTo(21.4f, 20f); lineTo(2.6f, 20f); close()
        moveTo(12f, 10f); lineTo(12f, 14.6f)
        moveTo(12f, 17f); lineTo(12f, 17.4f)
    }

    val Home: ImageVector = stroked("home") {
        moveTo(3.5f, 11f); lineTo(12f, 3.8f); lineTo(20.5f, 11f)
        moveTo(5.6f, 10f); lineTo(5.6f, 20f); lineTo(18.4f, 20f); lineTo(18.4f, 10f)
    }

    // File kinds. The page outline is shared so documents read as one family.

    private fun PathBuilder.page() {
        moveTo(6f, 3f); lineTo(14f, 3f); lineTo(19f, 8f); lineTo(19f, 21f); lineTo(6f, 21f); close()
        moveTo(14f, 3f); lineTo(14f, 8f); lineTo(19f, 8f)
    }

    private fun PathBuilder.ring(cx: Float, cy: Float, r: Float) {
        moveTo(cx - r, cy)
        arcToRelative(r, r, 0f, true, true, 2 * r, 0f)
        arcToRelative(r, r, 0f, true, true, -2 * r, 0f)
    }

    val Document: ImageVector = stroked("kind_document", 1.7f) {
        page()
        moveTo(9f, 12f); lineTo(16f, 12f)
        moveTo(9f, 15f); lineTo(16f, 15f)
        moveTo(9f, 18f); lineTo(13f, 18f)
    }

    val Pdf: ImageVector = stroked("kind_pdf", 1.7f) {
        page()
        moveTo(8.5f, 17.5f)
        curveTo(10f, 13f, 11.5f, 11f, 12.5f, 12.8f)
        curveTo(13.5f, 14.6f, 15f, 15.4f, 16.5f, 13.5f)
    }

    val Spreadsheet: ImageVector = stroked("kind_sheet", 1.7f) {
        moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 19f); lineTo(4f, 19f); close()
        moveTo(4f, 9.7f); lineTo(20f, 9.7f)
        moveTo(4f, 14.3f); lineTo(20f, 14.3f)
        moveTo(10f, 5f); lineTo(10f, 19f)
    }

    val Presentation: ImageVector = stroked("kind_slides", 1.7f) {
        moveTo(3f, 4.5f); lineTo(21f, 4.5f)
        moveTo(4.5f, 4.5f); lineTo(4.5f, 15.5f); lineTo(19.5f, 15.5f); lineTo(19.5f, 4.5f)
        moveTo(12f, 15.5f); lineTo(12f, 19f)
        moveTo(8.5f, 20.5f); lineTo(12f, 19f); lineTo(15.5f, 20.5f)
        moveTo(9f, 12.5f); lineTo(9f, 10.5f)
        moveTo(12f, 12.5f); lineTo(12f, 8f)
        moveTo(15f, 12.5f); lineTo(15f, 9.5f)
    }

    val TextLines: ImageVector = stroked("kind_text", 1.8f) {
        moveTo(5f, 6f); lineTo(19f, 6f)
        moveTo(5f, 10f); lineTo(19f, 10f)
        moveTo(5f, 14f); lineTo(19f, 14f)
        moveTo(5f, 18f); lineTo(13f, 18f)
    }

    val Code: ImageVector = stroked("kind_code", 1.8f) {
        moveTo(8.5f, 7f); lineTo(3.5f, 12f); lineTo(8.5f, 17f)
        moveTo(15.5f, 7f); lineTo(20.5f, 12f); lineTo(15.5f, 17f)
        moveTo(13.5f, 5f); lineTo(10.5f, 19f)
    }

    val Data: ImageVector = stroked("kind_data", 1.7f) {
        moveTo(9f, 4f); curveTo(7f, 4f, 7f, 5f, 7f, 7f); lineTo(7f, 10f)
        curveTo(7f, 11.2f, 6f, 12f, 5f, 12f); curveTo(6f, 12f, 7f, 12.8f, 7f, 14f)
        lineTo(7f, 17f); curveTo(7f, 19f, 7f, 20f, 9f, 20f)
        moveTo(15f, 4f); curveTo(17f, 4f, 17f, 5f, 17f, 7f); lineTo(17f, 10f)
        curveTo(17f, 11.2f, 18f, 12f, 19f, 12f); curveTo(18f, 12f, 17f, 12.8f, 17f, 14f)
        lineTo(17f, 17f); curveTo(17f, 19f, 17f, 20f, 15f, 20f)
        moveTo(12f, 12f); lineTo(12.01f, 12f)
    }

    val Archive: ImageVector = stroked("kind_archive", 1.7f) {
        moveTo(3f, 4f); lineTo(21f, 4f); lineTo(21f, 8f); lineTo(3f, 8f); close()
        moveTo(4.5f, 8f); lineTo(4.5f, 20f); lineTo(19.5f, 20f); lineTo(19.5f, 8f)
        moveTo(10f, 12f); lineTo(14f, 12f)
    }

    val App: ImageVector = stroked("kind_app", 1.7f) {
        moveTo(7f, 3f); lineTo(17f, 3f); lineTo(17f, 21f); lineTo(7f, 21f); close()
        moveTo(11f, 18f); lineTo(13f, 18f)
        moveTo(12f, 7f); lineTo(12f, 13f)
        moveTo(9.5f, 10.5f); lineTo(12f, 13f); lineTo(14.5f, 10.5f)
    }

    val Book: ImageVector = stroked("kind_book", 1.7f) {
        moveTo(12f, 6f); curveTo(10f, 4.5f, 6.5f, 4.5f, 3.5f, 5f); lineTo(3.5f, 19f)
        curveTo(6.5f, 18.5f, 10f, 18.5f, 12f, 20f); curveTo(14f, 18.5f, 17.5f, 18.5f, 20.5f, 19f)
        lineTo(20.5f, 5f); curveTo(17.5f, 4.5f, 14f, 4.5f, 12f, 6f); close()
        moveTo(12f, 6f); lineTo(12f, 20f)
    }

    val Database: ImageVector = stroked("kind_database", 1.7f) {
        moveTo(5f, 6f)
        arcToRelative(7f, 2.5f, 0f, true, false, 14f, 0f)
        arcToRelative(7f, 2.5f, 0f, true, false, -14f, 0f)
        moveTo(5f, 6f); lineTo(5f, 18f)
        arcToRelative(7f, 2.5f, 0f, false, false, 14f, 0f)
        lineTo(19f, 6f)
        moveTo(5f, 12f)
        arcToRelative(7f, 2.5f, 0f, false, false, 14f, 0f)
    }

    val Key: ImageVector = stroked("kind_key", 1.8f) {
        ring(8f, 15.5f, 3.5f)
        moveTo(10.5f, 13f); lineTo(19f, 4.5f)
        moveTo(16f, 7.5f); lineTo(18.5f, 10f)
        moveTo(13.8f, 9.7f); lineTo(15.6f, 11.5f)
    }

    val Disc: ImageVector = stroked("kind_disc", 1.7f) {
        ring(12f, 12f, 8.5f)
        ring(12f, 12f, 2.5f)
    }

    val Font: ImageVector = stroked("kind_font", 1.9f) {
        moveTo(5f, 20f); lineTo(12f, 4f); lineTo(19f, 20f)
        moveTo(8f, 14f); lineTo(16f, 14f)
    }

    val Video: ImageVector = stroked("kind_video", 1.7f) {
        moveTo(3.5f, 5.5f); lineTo(20.5f, 5.5f); lineTo(20.5f, 18.5f); lineTo(3.5f, 18.5f); close()
        moveTo(10f, 9f); lineTo(15f, 12f); lineTo(10f, 15f); close()
    }

    val Audio: ImageVector = stroked("kind_audio", 1.7f) {
        ring(7.5f, 18f, 2.5f)
        ring(16.5f, 15.5f, 2.5f)
        moveTo(10f, 18f); lineTo(10f, 5f); lineTo(19f, 3.5f); lineTo(19f, 15.5f)
        moveTo(10f, 8.5f); lineTo(19f, 7f)
    }

    val Eye: ImageVector = stroked("eye", 1.8f) {
        moveTo(2.5f, 12f)
        curveTo(5f, 7f, 8.5f, 5f, 12f, 5f); curveTo(15.5f, 5f, 19f, 7f, 21.5f, 12f)
        curveTo(19f, 17f, 15.5f, 19f, 12f, 19f); curveTo(8.5f, 19f, 5f, 17f, 2.5f, 12f); close()
        ring(12f, 12f, 3f)
    }

    val Health: ImageVector = stroked("health", 1.8f) {
        moveTo(3f, 12f); lineTo(7f, 12f); lineTo(9.5f, 6f); lineTo(14f, 18f); lineTo(16.5f, 12f); lineTo(21f, 12f)
    }
}
