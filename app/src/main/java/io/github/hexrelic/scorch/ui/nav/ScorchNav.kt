package io.github.hexrelic.scorch.ui.nav

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import io.github.hexrelic.scorch.core.JobEngine
import io.github.hexrelic.scorch.core.JobRequest
import io.github.hexrelic.scorch.core.ShredMethod
import io.github.hexrelic.scorch.core.SortBy
import io.github.hexrelic.scorch.data.AppSettings
import io.github.hexrelic.scorch.data.IncomingFiles
import io.github.hexrelic.scorch.data.IncomingResolver
import io.github.hexrelic.scorch.data.SettingsRepository
import io.github.hexrelic.scorch.service.ShredService
import io.github.hexrelic.scorch.ui.screens.AboutScreen
import io.github.hexrelic.scorch.ui.screens.BrowserScreen
import io.github.hexrelic.scorch.ui.screens.ConfirmScreen
import io.github.hexrelic.scorch.ui.screens.FreeSpaceScreen
import io.github.hexrelic.scorch.ui.screens.LegalDoc
import io.github.hexrelic.scorch.ui.screens.LegalScreen
import io.github.hexrelic.scorch.ui.screens.MetadataScreen
import io.github.hexrelic.scorch.ui.screens.ProgressScreen
import io.github.hexrelic.scorch.ui.screens.SettingsScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private object Routes {
    const val BROWSER = "browser"
    const val CONFIRM = "confirm"
    const val METADATA = "metadata"
    const val FREE_SPACE = "freespace"
    const val PROGRESS = "progress"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
    const val LEGAL = "legal/{doc}"
    fun legal(doc: LegalDoc) = "legal/${doc.name}"
}

/**
 * @param requestAuth re-authentication gate invoked immediately before a destructive job is
 * handed to the service. When the launch lock is off this simply invokes the continuation.
 */
@Composable
fun ScorchNavHost(
    settings: AppSettings,
    repository: SettingsRepository,
    requestAuth: (String, () -> Unit) -> Unit,
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val jobState by JobEngine.state.collectAsStateWithLifecycle()

    var pendingSelection by remember { mutableStateOf<List<String>>(emptyList()) }
    var confirmNotice by remember { mutableStateOf<String?>(null) }
    var resolving by remember { mutableStateOf(false) }
    var unresolved by remember { mutableStateOf<List<IncomingResolver.Outcome.NotFound>>(emptyList()) }

    suspend fun handleIncoming(links: List<android.net.Uri>) {
        if (JobEngine.busy) {
            Toast.makeText(context, "A job is already running. Try again when it is done.", Toast.LENGTH_LONG).show()
            navController.navigate(Routes.PROGRESS) { launchSingleTop = true }
            return
        }
        resolving = true
        val outcomes = try {
            withContext(Dispatchers.IO) {
                val resolver = IncomingResolver(context)
                links.map(resolver::resolve)
            }
        } finally {
            resolving = false
        }
        val found = outcomes.filterIsInstance<IncomingResolver.Outcome.Found>()
            .map { it.file.absolutePath }.distinct()
        val missing = outcomes.filterIsInstance<IncomingResolver.Outcome.NotFound>()
        if (found.isEmpty()) {
            unresolved = missing
            return
        }
        pendingSelection = found
        confirmNotice = if (missing.isEmpty()) {
            "Opened from another app. Check the folder shown under the name is the file you mean."
        } else {
            "Opened from another app. ${missing.size} of ${outcomes.size} could not be matched to a " +
                "file and are left out: ${missing.joinToString { it.label }}."
        }
        navController.navigate(Routes.CONFIRM) {
            popUpTo(Routes.BROWSER) { inclusive = false }
            launchSingleTop = true
        }
    }

    // "Open with" / "Share": find the real files, then show the normal confirm screen.
    // One collector for the whole screen: keying an effect on the queue would cancel the
    // lookup the moment take() empties it.
    LaunchedEffect(Unit) {
        IncomingFiles.pending.collect { queued ->
            if (queued.isNotEmpty()) handleIncoming(IncomingFiles.take())
        }
    }

    if (resolving) {
        AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            title = { Text("Finding the file") },
            text = { Text("Checking which file the other app means\u2026") },
        )
    }
    if (unresolved.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { unresolved = emptyList() },
            confirmButton = { TextButton(onClick = { unresolved = emptyList() }) { Text("OK") } },
            title = { Text(if (unresolved.size == 1) "Can't shred this file" else "Can't shred these files") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    unresolved.take(5).forEach { Text("${it.label}: ${it.reason}") }
                    if (unresolved.size > 5) Text("and ${unresolved.size - 5} more")
                }
            },
        )
    }

    fun startJob(subtitle: String, build: () -> JobRequest) {
        if (JobEngine.busy) {
            // The service would ignore a second request, and the user would watch the first
            // job's progress thinking it was this one.
            Toast.makeText(context, "A job is already running. Try again when it is done.", Toast.LENGTH_LONG).show()
            navController.navigate(Routes.PROGRESS) { launchSingleTop = true }
            return
        }
        val launch = {
            ShredService.start(context, build())
            navController.navigate(Routes.PROGRESS)
        }
        if (settings.lockBeforeDestruction) requestAuth(subtitle, launch) else launch()
    }

    NavHost(navController = navController, startDestination = Routes.BROWSER) {

        composable(Routes.BROWSER) {
            BrowserScreen(
                settings = settings,
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenAbout = { navController.navigate(Routes.ABOUT) },
                onOpenFreeSpace = { navController.navigate(Routes.FREE_SPACE) },
                onShred = { paths ->
                    pendingSelection = paths
                    confirmNotice = null
                    navController.navigate(Routes.CONFIRM)
                },
                onCleanMetadata = { paths ->
                    pendingSelection = paths
                    navController.navigate(Routes.METADATA)
                },
                onCycleSort = {
                    scope.launch {
                        val order = SortBy.entries.toList()
                        val next = order[(order.indexOf(settings.sortBy) + 1) % order.size]
                        repository.setSortBy(next)
                    }
                },
            )
        }

        composable(Routes.CONFIRM) {
            ConfirmScreen(
                paths = pendingSelection,
                settings = settings,
                notice = confirmNotice,
                onMethodChange = { method: ShredMethod -> scope.launch { repository.setMethod(method) } },
                onConfirm = {
                    val paths = pendingSelection
                    startJob("Confirm shredding of ${paths.size} item(s)") {
                        JobRequest.Shred(paths, settings.toShredOptions())
                    }
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.METADATA) {
            MetadataScreen(
                paths = pendingSelection,
                settings = settings,
                onClean = {
                    val paths = pendingSelection
                    startJob("Confirm metadata rewrite") {
                        JobRequest.Metadata(paths, settings.toShredOptions())
                    }
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.FREE_SPACE) {
            FreeSpaceScreen(
                settings = settings,
                onStart = { volume ->
                    startJob("Confirm free space wipe") {
                        JobRequest.FreeSpace(volume, settings.toShredOptions())
                    }
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.PROGRESS) {
            ProgressScreen(
                state = jobState,
                onCancel = { ShredService.cancel(context) },
                onDone = {
                    JobEngine.acknowledge()
                    pendingSelection = emptyList()
                    navController.popBackStack(Routes.BROWSER, inclusive = false)
                },
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                settings = settings,
                repository = repository,
                onOpenAbout = { navController.navigate(Routes.ABOUT) },
                onOpenLegal = { doc -> navController.navigate(Routes.legal(doc)) },
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.LEGAL) { entry ->
            val doc = entry.arguments?.getString("doc")
                ?.let { name -> LegalDoc.entries.firstOrNull { it.name == name } }
                ?: LegalDoc.NOTICE
            LegalScreen(
                doc = doc,
                edgeSwipe = settings.edgeSwipeBack,
                onOpenDoc = { other -> navController.navigate(Routes.legal(other)) },
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.ABOUT) {
            AboutScreen(
                edgeSwipe = settings.edgeSwipeBack,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
