@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package io.github.hexrelic.scorch.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import io.github.hexrelic.scorch.BuildConfig
import io.github.hexrelic.scorch.ui.components.Banner
import io.github.hexrelic.scorch.ui.components.KeyValue
import io.github.hexrelic.scorch.ui.components.ScorchCard
import io.github.hexrelic.scorch.ui.components.SectionHeader
import io.github.hexrelic.scorch.ui.components.edgeSwipeBack
import io.github.hexrelic.scorch.ui.icons.ScorchIcons

private const val LIMITS = """Scorch overwrites the logical extent of a file: it seeks to offset zero and writes the file's own length, then calls fsync. On a rotating disk that is the end of the story. On the flash storage inside every Android phone it is not, and no application running without root can make it so.

The flash translation layer sits between the filesystem and the NAND. When you overwrite a logical block, the controller usually writes the new data to a fresh physical page and marks the old one stale, because erase blocks are far larger than pages and wear levelling wants writes spread evenly. The old contents stay in the stale page until garbage collection reclaims it, which happens on the controller's schedule, not yours. Over-provisioned capacity, reserved for wear levelling and bad block replacement, is never addressable from the host at all.

Three consequences follow.

First, a multi-pass schedule is unlikely to buy you anything over a single random pass on flash. Each pass usually lands on new physical pages, and each one adds wear to the flash. The historical case for 3, 7 or 35 pass sequences came from magnetic recording and residual analogue signal on track edges, which has no analogue here. Scorch ships the multi-pass schedules because operators are often required to name one in a procedure, not because the extra passes are known to help.

Second, filesystem structures are outside reach. ext4 and f2fs journals, the inode table, extent trees and directory blocks are written by the kernel. An unprivileged process cannot address them. Scorch approximates: it renames a file several times before unlinking, so the surviving directory entry carries a meaningless name; it truncates before unlink; and free space wiping plus optional inode saturation forces reuse of freed structures. All of that is best effort and none of it is a guarantee.

Third, copies you did not make still exist. Thumbnails in MediaStore, the thumbnail cache, backups, cloud sync, other apps' caches, and previous versions kept by a copy-on-write filesystem are all separate objects. Shredding the file you can see does not touch them.

If the data is genuinely sensitive, the correct control is that it was encrypted at rest before it was ever written. Destroying the key destroys the data everywhere at once, including in pages the FTL retired years ago. File shredding is a useful hygiene measure and a reasonable defence against casual forensic recovery tools. It does not protect 100% against advanced forensic techniques, and it is not a defence against a well resourced adversary with physical access to the NAND."""

@Composable
fun AboutScreen(edgeSwipe: Boolean, onBack: () -> Unit) {
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .edgeSwipeBack(edgeSwipe, onBack),
        topBar = {
            TopAppBar(
                title = { Text("About Scorch") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(ScorchIcons.Back, contentDescription = "Back") }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Banner(
                    icon = ScorchIcons.Warning,
                    title = "What overwriting can and cannot do",
                    body = "Read this before relying on any file shredder on a phone.",
                    accent = MaterialTheme.colorScheme.error,
                )
            }
            item {
                ScorchCard {
                    Text(
                        LIMITS,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }

            item { SectionHeader("Privacy") }
            item {
                ScorchCard {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            "Scorch has no INTERNET permission. The manifest removes it explicitly, " +
                                "along with network state and location, so the process cannot open " +
                                "a socket even if a dependency tried. There is no analytics SDK, no " +
                                "crash reporter, no advertising identifier, and no update check. " +
                                "Cloud backup and device transfer are disabled for the app's data. " +
                                "Scorch stores its settings file and, only after a crash, a local " +
                                "crash report that it shows you on the next launch.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }

            item { SectionHeader("Permissions and why") }
            item {
                ScorchCard {
                    Column(Modifier.padding(16.dp)) {
                        KeyValue("MANAGE_EXTERNAL_STORAGE", "in-place overwrite of real paths")
                        KeyValue("USE_BIOMETRIC", "authentication gate")
                        KeyValue("FOREGROUND_SERVICE + DATA_SYNC", "long jobs survive backgrounding")
                        KeyValue("POST_NOTIFICATIONS", "progress and cancel control")
                        KeyValue("WAKE_LOCK", "the CPU stays up mid-overwrite")
                    }
                }
            }

            item { SectionHeader("Build") }
            item {
                ScorchCard {
                    Column(Modifier.padding(16.dp)) {
                        KeyValue("Version", BuildConfig.VERSION_NAME)
                        KeyValue("Application ID", BuildConfig.APPLICATION_ID)
                        KeyValue("Build type", BuildConfig.BUILD_TYPE)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Copyright © 2026 HexRelic. GPL-3.0-or-later, no warranty. " +
                                "Privacy policy, terms, license and open source credits: " +
                                "Settings, Legal.",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
