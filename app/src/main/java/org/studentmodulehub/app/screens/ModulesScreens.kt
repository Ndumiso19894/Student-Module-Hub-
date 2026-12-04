package org.studentmodulehub.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/* ------------------------------------------------------------------------- */
/* Study modules (root of the Modules tab)                                    */
/* ------------------------------------------------------------------------- */

private val SORT_OPTIONS = listOf("Recently updated", "A to Z", "Z to A")

@Composable
fun ModulesScreen(
    folders: List<DriveModuleFolder>,
    favorites: Set<String>,
    busy: Boolean,
    errorMessage: String?,
    online: Boolean,
    onOpenFolder: (DriveModuleFolder) -> Unit,
    onToggleFavorite: (DriveModuleFolder) -> Unit,
    onRefresh: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(SORT_OPTIONS[0]) }

    val visible = folders
        .filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }
        .let { list ->
            when (sort) {
                "A to Z" -> list.sortedBy { it.name.lowercase(java.util.Locale.ROOT) }
                "Z to A" -> list.sortedByDescending { it.name.lowercase(java.util.Locale.ROOT) }
                else -> list
            }
        }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = Space.gutter)) {
            ScreenLead("Study modules", "Every learning material, organised by module.")
            Spacer(Modifier.height(Space.md))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius.card))
                    .background(Navy)
                    .padding(Space.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.sm)
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    Text("YOUR STUDY LIBRARY", color = Gold, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
                    Text("Everything in its place.", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Open a module to explore its folders and learning materials.", color = SoftGold, style = MaterialTheme.typography.bodySmall)
                }
                Image(
                    painter = painterResource(R.drawable.smh_illustration_modules),
                    contentDescription = null,
                    modifier = Modifier.size(82.dp),
                    contentScale = ContentScale.Fit
                )
            }
            Spacer(Modifier.height(Space.md))
            HubSearchField(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Search module code or name",
                onClear = { query = "" }
            )
            Spacer(Modifier.height(Space.sm))
            Row(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                Box(Modifier.weight(1f)) {
                    HubDropdown(label = "Sort", value = sort, options = SORT_OPTIONS, onSelect = { sort = it })
                }
                androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
                    HubButton(
                        label = "Refresh",
                        onClick = onRefresh,
                        variant = HubButtonVariant.Secondary,
                        enabled = !busy
                    )
                }
            }
            Spacer(Modifier.height(Space.md))
        }
        when {
            busy && folders.isEmpty() -> Column(Modifier.fillMaxSize(), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                HubStatePanel(
                    kind = HubStateKind.Loading,
                    title = "Loading modules",
                    message = "Fetching your study library from the server…"
                )
            }
            !online && folders.isEmpty() -> HubStatePanel(
                kind = HubStateKind.Offline,
                title = "You appear to be offline",
                message = "Check your connection and try again. Your modules will load once the internet is available.",
                actionLabel = "Try again",
                onAction = onRefresh,
                modifier = Modifier.padding(horizontal = Space.gutter)
            )
            folders.isEmpty() && errorMessage != null -> HubStatePanel(
                kind = HubStateKind.Error,
                title = "Modules could not be loaded",
                message = errorMessage,
                actionLabel = "Try again",
                onAction = onRefresh,
                modifier = Modifier.padding(horizontal = Space.gutter)
            )
            folders.isEmpty() -> Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = Space.gutter)
            ) {
                HubStatePanel(
                    kind = HubStateKind.Empty,
                    title = "No modules yet",
                    message = "No module folders are available at the moment. Please check back later."
                )
            }
            visible.isEmpty() -> Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = Space.gutter)
            ) {
                HubStatePanel(
                    kind = HubStateKind.Empty,
                    title = "No matches",
                    message = "No module matches “${query.trim()}”. Try a different module code or name."
                )
            }
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 156.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = Space.gutter,
                    end = Space.gutter,
                    top = Space.xs,
                    bottom = Space.xxl
                ),
                horizontalArrangement = Arrangement.spacedBy(Space.md),
                verticalArrangement = Arrangement.spacedBy(Space.md)
            ) {
                gridItems(visible, key = { it.id }) { folder ->
                    ModuleGridCard(
                        folder = folder,
                        favorite = folder.id in favorites,
                        onOpen = { onOpenFolder(folder) },
                        onToggleFavorite = { onToggleFavorite(folder) }
                    )
                }
            }
        }
    }
}

/* ------------------------------------------------------------------------- */
/* Module folder (study materials)                                            */
/* ------------------------------------------------------------------------- */

@Composable
fun FolderScreen(
    entry: Screen,
    contents: DriveFolderContents?,
    busy: Boolean,
    errorMessage: String?,
    online: Boolean,
    backend: Backend,
    moduleName: String,
    downloadProgress: Map<String, Pair<Long, Long>>,
    activeDownloads: Set<String>,
    canDownload: Boolean,
    onOpenSubfolder: (DriveModuleFolder) -> Unit,
    onOpenViewer: (DriveFolderPdf) -> Unit,
    onDownload: (DriveFolderPdf) -> Unit,
    onRetry: () -> Unit,
    onOpenParent: () -> Unit
) {
    var query by rememberSaveable(entry.key) { mutableStateOf("") }
    var display by rememberSaveable(entry.key) { mutableStateOf("Thumbnails") }
    var page by rememberSaveable(entry.key) { mutableIntStateOf(0) }

    val folders = contents?.folders ?: emptyList()
    val pdfs = (contents?.pdfs ?: emptyList())
        .filter { query.isBlank() || cleanDrivePdfTitle(it.name, moduleName).contains(query.trim(), true) || it.name.contains(query.trim(), true) }
    val pageSize = 8
    val maxPage = ((pdfs.size - 1).coerceAtLeast(0)) / pageSize
    val safePage = page.coerceIn(0, maxPage)
    val pagePdfs = pdfs.drop(safePage * pageSize).take(pageSize)
    val folderId = entry.arg.orEmpty()

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = Space.gutter)) {
            if (entry.trail.size > 1) {
                Text(
                    entry.trail.joinToString("  ›  ") { it.name },
                    style = MaterialTheme.typography.labelSmall,
                    color = Muted,
                    modifier = Modifier.padding(bottom = Space.xs)
                )
                Text(
                    "Open parent folder",
                    style = MaterialTheme.typography.labelLarge,
                    color = Blue,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clickable(onClickLabel = "Open parent folder", onClick = onOpenParent)
                        .padding(vertical = Space.xs)
                )
            }
            Spacer(Modifier.height(Space.xs))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius.card))
                    .background(Navy)
                    .padding(Space.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.sm)
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    Text("MODULE MATERIALS", color = Gold, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
                    Text("Find what you need.", color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("Browse folders and open your study files.", color = SoftGold, style = MaterialTheme.typography.bodySmall)
                }
                Image(
                    painter = painterResource(R.drawable.smh_illustration_materials),
                    contentDescription = null,
                    modifier = Modifier.size(76.dp),
                    contentScale = ContentScale.Fit
                )
            }
            Spacer(Modifier.height(Space.sm))
            HubSearchField(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Search documents in this module",
                onClear = { query = "" }
            )
            Spacer(Modifier.height(Space.sm))
            HubDropdown(
                label = "Display",
                value = display,
                options = listOf("Thumbnails", "List"),
                onSelect = { display = it }
            )
            Spacer(Modifier.height(Space.md))
        }

        when {
            busy && contents == null -> CenteredState { HubStatePanel(kind = HubStateKind.Loading, title = "Opening module", message = "Loading folders and documents…") }
            contents == null && errorMessage != null -> CenteredState(horizontal = true) {
                HubStatePanel(
                    kind = if (!online) HubStateKind.Offline else HubStateKind.Error,
                    title = if (!online) "You appear to be offline" else "Materials could not be loaded",
                    message = if (!online) "Reconnect and try again to load this module." else errorMessage,
                    actionLabel = "Try again",
                    onAction = onRetry
                )
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, bottom = Space.xxl),
                verticalArrangement = Arrangement.spacedBy(Space.md)
            ) {
                if (folders.isNotEmpty()) {
                    item { SectionHeader(title = "Folders", subtitle = "${folders.size} folder${if (folders.size == 1) "" else "s"}") }
                    items(folders, key = { "folder-" + it.id }) { sub ->
                        CatalogueRow(
                            title = sub.name,
                            subtitle = "Subfolder · open to browse its files",
                            icon = Icons.Filled.Folder,
                            actionLabel = "Open folder ${sub.name}",
                            onClick = { onOpenSubfolder(sub) }
                        )
                    }
                }
                // Only show the documents section when it has content or the user is searching.
                // A folder containing subfolders is not an empty module just because this level
                // has no PDFs of its own.
                if (pdfs.isNotEmpty() || query.isNotBlank()) {
                    item { SectionHeader(title = "Documents", subtitle = "${pdfs.size} PDF${if (pdfs.size == 1) "" else "s"} in this module") }
                }
                if (pdfs.isEmpty() && query.isNotBlank()) {
                    item {
                        HubStatePanel(
                            kind = HubStateKind.Empty,
                            title = "No matching documents",
                            message = "No document matches “${query.trim()}” in this module.",
                            compact = true
                        )
                    }
                }
                items(pagePdfs, key = { it.id }) { pdf ->
                    DocumentRow(
                        pdf = pdf,
                        folderId = folderId,
                        backend = backend,
                        moduleName = moduleName,
                        progress = downloadProgress[pdf.id],
                        active = pdf.id in activeDownloads,
                        enabled = canDownload,
                        compact = display == "List",
                        onPreview = { onOpenViewer(pdf) },
                        onDownload = { onDownload(pdf) }
                    )
                }
                if (pdfs.size > pageSize) {
                    item {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            HubButton(
                                label = "Previous",
                                onClick = { page = (safePage - 1).coerceAtLeast(0) },
                                enabled = safePage > 0,
                                variant = HubButtonVariant.Secondary,
                                fullWidth = false
                            )
                            Text(
                                "Page ${safePage + 1} of ${maxPage + 1}",
                                color = Muted,
                                style = MaterialTheme.typography.labelMedium
                            )
                            HubButton(
                                label = "Next",
                                onClick = { page = (safePage + 1).coerceAtMost(maxPage) },
                                enabled = safePage < maxPage,
                                variant = HubButtonVariant.Secondary,
                                fullWidth = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CenteredState(horizontal: Boolean = false, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = if (horizontal) Space.gutter else Space.xxl),
        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
    ) { content() }
}

/* ------------------------------------------------------------------------- */
/* Document viewer (immersive)                                                */
/* ------------------------------------------------------------------------- */

@Composable
fun ViewerScreen(
    entry: Screen,
    backend: Backend,
    onBack: () -> Unit,
    onDownload: () -> Unit
) {
    val pdf = entry.viewer ?: return
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Navy)
                    .statusBarsPadding()
                    .padding(end = Space.md),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                androidx.compose.material3.IconButton(onClick = onBack) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "Close viewer and go back", tint = androidx.compose.ui.graphics.Color.White)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        cleanDrivePdfTitle(pdf.name, ""),
                        style = MaterialTheme.typography.titleSmall,
                        color = androidx.compose.ui.graphics.Color.White,
                        maxLines = 1
                    )
                    Text(
                        "Document viewer · ${drivePdfCategory(pdf.name)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SoftGold
                    )
                }
            }
            Box(Modifier.weight(1f)) {
                DrivePdfPreviewScreen(
                    pdf = pdf,
                    folderId = entry.trail.lastOrNull()?.id.orEmpty(),
                    backend = backend,
                    onBack = onBack,
                    onDownload = onDownload
                )
            }
        }
    }
}
