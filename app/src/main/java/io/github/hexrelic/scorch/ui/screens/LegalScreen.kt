@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package io.github.hexrelic.scorch.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.hexrelic.scorch.ui.components.edgeSwipeBack
import io.github.hexrelic.scorch.ui.icons.ScorchIcons
import io.github.hexrelic.scorch.util.MarkdownLite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/** The legal documents bundled in assets/legal (copied from the repository at build time). */
enum class LegalDoc(val file: String, val title: String, val italian: String? = null, val titleIt: String? = null) {
    PRIVACY("PRIVACY.md", "Privacy policy", "PRIVACY.it.md", "Informativa sulla privacy"),
    TERMS("TERMS.md", "Terms of use", "TERMS.it.md", "Condizioni d'uso"),
    NOTICE("LEGAL-NOTICE.md", "Owner and legal notice", "LEGAL-NOTICE.it.md", "Note legali"),
    LICENSE("LICENSE", "License"),
    OPEN_SOURCE("THIRD_PARTY_LICENSES.md", "Open source licenses"),
    TRADEMARKS("TRADEMARKS.md", "Name and logo");

    companion object {
        /** The document a file name belongs to, in either language. */
        fun forFile(name: String): LegalDoc? = entries.firstOrNull { it.file == name || it.italian == name }
    }
}

private const val REPO = "https://github.com/HexRelic/scorch/blob/main/"

/** Where each bundled file lives in the repository, for resolving its relative links. */
private fun repoDir(file: String): String =
    if (LegalDoc.forFile(file)?.italian != null) "docs/legal/" else ""

/** "../../TRADEMARKS.md" seen from docs/legal/ is "TRADEMARKS.md". */
private fun resolve(dir: String, target: String): String {
    val parts = (dir + target).split('/').fold(mutableListOf<String>()) { acc, part ->
        when (part) {
            "", "." -> Unit
            ".." -> if (acc.isNotEmpty()) acc.removeAt(acc.size - 1)
            else -> acc += part
        }
        acc
    }
    return parts.joinToString("/")
}

private fun openExternal(context: Context, url: String) {
    try {
        val action = if (url.startsWith("mailto:")) Intent.ACTION_SENDTO else Intent.ACTION_VIEW
        context.startActivity(Intent(action, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        android.widget.Toast.makeText(context, url.removePrefix("mailto:"), android.widget.Toast.LENGTH_LONG).show()
    }
}

@Composable
fun LegalScreen(
    doc: LegalDoc,
    edgeSwipe: Boolean,
    onOpenDoc: (LegalDoc) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var italian by rememberSaveable(doc) {
        mutableStateOf(doc.italian != null && Locale.getDefault().language == "it")
    }
    val file = if (italian && doc.italian != null) doc.italian else doc.file

    val blocks by produceState<List<MarkdownLite.Block>?>(null, file) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val text = context.assets.open("legal/$file").bufferedReader().use { it.readText() }
                if (file.endsWith(".md")) MarkdownLite.parse(text) else MarkdownLite.plain(text)
            }.getOrElse { listOf(MarkdownLite.Paragraph("This document is missing from the build.")) }
        }
    }

    fun onLink(target: String) {
        when {
            target.startsWith("#") -> {
                val index = blocks?.indexOfFirst { it is MarkdownLite.Heading && it.anchor == target.drop(1) } ?: -1
                if (index >= 0) scope.launch { listState.animateScrollToItem(index) }
            }
            target.startsWith("http://") || target.startsWith("https://") || target.startsWith("mailto:") ->
                openExternal(context, target)
            else -> {
                val path = resolve(repoDir(file), target.substringBefore('#'))
                val name = path.substringAfterLast('/')
                val other = LegalDoc.forFile(name)
                when {
                    other == doc && doc.italian != null -> italian = name == doc.italian
                    other != null -> onOpenDoc(other)
                    else -> openExternal(context, REPO + path)
                }
            }
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .edgeSwipeBack(edgeSwipe, onBack),
        topBar = {
            TopAppBar(
                title = { Text(if (italian && doc.titleIt != null) doc.titleIt else doc.title) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(ScorchIcons.Back, contentDescription = "Back") }
                },
                actions = {
                    if (doc.italian != null) {
                        TextButton(onClick = { italian = !italian }) {
                            Text(if (italian) "English" else "Italiano")
                        }
                    }
                },
            )
        },
    ) { padding ->
        val content = blocks
        if (content == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(content) { _, block -> BlockView(block, ::onLink) }
        }
    }
}

@Composable
private fun BlockView(block: MarkdownLite.Block, onLink: (String) -> Unit) {
    val body = MaterialTheme.typography.bodyMedium
    when (block) {
        is MarkdownLite.Heading -> Text(
            rich(block.text, onLink),
            style = when (block.level) {
                1 -> MaterialTheme.typography.headlineSmall
                2 -> MaterialTheme.typography.titleLarge
                else -> MaterialTheme.typography.titleMedium
            },
            color = if (block.level == 1) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = if (block.level == 1) 4.dp else 14.dp),
        )
        is MarkdownLite.Paragraph -> Text(rich(block.text, onLink), style = body)
        is MarkdownLite.Item -> Row {
            Text(block.marker, style = body, modifier = Modifier.width(if (block.marker == "•") 16.dp else 26.dp))
            Text(rich(block.text, onLink), style = body, modifier = Modifier.weight(1f))
        }
        is MarkdownLite.Table -> Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            val all = listOfNotNull(block.header) + block.rows
            // Columns share the width by the length of their longest cell, so an emoji or a
            // version number doesn't take as much room as a library name.
            val columns = all.maxOfOrNull { it.size } ?: 0
            val weights = (0 until columns).map { col ->
                all.maxOf { row -> row.getOrNull(col)?.let(::visibleLength) ?: 0 }.coerceIn(2, 40).toFloat()
            }
            all.forEachIndexed { index, row ->
                val isHeader = block.header != null && index == 0
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEachIndexed { col, cell ->
                        Text(
                            rich(cell, onLink),
                            style = if (isHeader) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodySmall,
                            color = if (col == 0 && !isHeader) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified,
                            modifier = Modifier.weight(weights[col]),
                        )
                    }
                }
            }
        }
        is MarkdownLite.Code -> Text(
            block.text,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(12.dp),
        )
        MarkdownLite.Rule -> HorizontalDivider(Modifier.padding(vertical = 6.dp))
    }
}

private fun visibleLength(cell: String): Int = MarkdownLite.inline(cell).sumOf { it.text.length }

@Composable
private fun rich(text: String, onLink: (String) -> Unit): AnnotatedString {
    val linkColor = MaterialTheme.colorScheme.primary
    val codeBackground = MaterialTheme.colorScheme.surfaceContainerHighest
    return remember(text, linkColor, codeBackground) {
        val linkStyle = TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))
        buildAnnotatedString {
            for (span in MarkdownLite.inline(text)) {
                val style = SpanStyle(
                    fontWeight = if (span.bold) FontWeight.SemiBold else null,
                    fontStyle = if (span.italic) FontStyle.Italic else null,
                    fontFamily = if (span.code) FontFamily.Monospace else null,
                    background = if (span.code) codeBackground else Color.Unspecified,
                )
                val link = span.link
                if (link != null) {
                    withLink(LinkAnnotation.Clickable(link, linkStyle) { onLink(link) }) {
                        withStyle(style) { append(span.text) }
                    }
                } else {
                    withStyle(style) { append(span.text) }
                }
            }
        }
    }
}
