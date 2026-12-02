package org.studentmodulehub.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/* ------------------------------------------------------------------------- */
/* Colleges                                                                   */
/* ------------------------------------------------------------------------- */

@Composable
fun CollegesScreen(
    colleges: List<College>,
    busy: Boolean,
    online: Boolean,
    onOpenCollege: (College) -> Unit,
    onRetry: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val visible = colleges.filter { query.isBlank() || it.name.contains(query.trim(), true) }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = Space.gutter)) {
            ScreenLead("Colleges", "Choose a college to browse its qualifications.")
            Spacer(Modifier.height(Space.md))
            HubSearchField(query = query, onQueryChange = { query = it }, placeholder = "Search colleges", onClear = { query = "" })
            Spacer(Modifier.height(Space.md))
        }
        when {
            busy && colleges.isEmpty() -> Centered { HubStatePanel(kind = HubStateKind.Loading, title = "Loading colleges", message = "Fetching the catalogue…") }
            colleges.isEmpty() && !online -> Centered(horizontal = true) {
                HubStatePanel(
                    kind = HubStateKind.Offline,
                    title = "You appear to be offline",
                    message = "The catalogue needs a connection. Reconnect and try again.",
                    actionLabel = "Try again",
                    onAction = onRetry
                )
            }
            colleges.isEmpty() -> Centered(horizontal = true) {
                HubStatePanel(
                    kind = HubStateKind.Empty,
                    title = "No colleges found",
                    message = "The catalogue has no colleges available yet."
                )
            }
            visible.isEmpty() -> Centered(horizontal = true) {
                HubStatePanel(kind = HubStateKind.Empty, title = "No matches", message = "No college matches “${query.trim()}”.")
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, bottom = Space.xxl),
                verticalArrangement = Arrangement.spacedBy(Space.md)
            ) {
                items(visible, key = { it.id }) { college ->
                    CatalogueRow(
                        title = college.name,
                        subtitle = "Browse qualifications offered by this college.",
                        icon = Icons.Filled.School,
                        actionLabel = "View qualifications of ${college.name}",
                        onClick = { onOpenCollege(college) }
                    )
                }
            }
        }
    }
}

/* ------------------------------------------------------------------------- */
/* Qualifications                                                             */
/* ------------------------------------------------------------------------- */

@Composable
fun QualificationsScreen(
    collegeName: String,
    qualifications: List<Qualification>,
    busy: Boolean,
    online: Boolean,
    onOpenQualification: (Qualification) -> Unit,
    onRetry: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val visible = qualifications.filter {
        query.isBlank() || it.title.contains(query.trim(), true) || it.qualificationCode.contains(query.trim(), true)
    }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = Space.gutter)) {
            ScreenLead(collegeName.ifBlank { "Qualifications" }, "Select a qualification to view its modules.")
            Spacer(Modifier.height(Space.md))
            HubSearchField(query = query, onQueryChange = { query = it }, placeholder = "Search qualification or code", onClear = { query = "" })
            Spacer(Modifier.height(Space.md))
        }
        when {
            busy && qualifications.isEmpty() -> Centered { HubStatePanel(kind = HubStateKind.Loading, title = "Loading qualifications", message = "Fetching the catalogue…") }
            qualifications.isEmpty() && !online -> Centered(horizontal = true) {
                HubStatePanel(
                    kind = HubStateKind.Offline,
                    title = "You appear to be offline",
                    message = "The catalogue needs a connection. Reconnect and try again.",
                    actionLabel = "Try again",
                    onAction = onRetry
                )
            }
            qualifications.isEmpty() -> Centered(horizontal = true) {
                HubStatePanel(kind = HubStateKind.Empty, title = "No qualifications found", message = "This college has no qualifications available yet.")
            }
            visible.isEmpty() -> Centered(horizontal = true) {
                HubStatePanel(kind = HubStateKind.Empty, title = "No matches", message = "No qualification matches “${query.trim()}”.")
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, bottom = Space.xxl),
                verticalArrangement = Arrangement.spacedBy(Space.md)
            ) {
                items(visible, key = { it.id }) { q ->
                    val details = listOf(
                        q.qualificationCode, q.level,
                        q.academicYear?.let { "Academic year $it" }.orEmpty(),
                        if (!q.published) "Draft" else ""
                    ).filter { it.isNotBlank() }.joinToString(" · ")
                    CatalogueRow(
                        title = q.title,
                        subtitle = if (details.isBlank()) "View modules" else details,
                        icon = Icons.Filled.MenuBook,
                        actionLabel = "View modules of ${q.title}",
                        onClick = { onOpenQualification(q) }
                    )
                }
            }
        }
    }
}

/* ------------------------------------------------------------------------- */
/* Module list (per qualification)                                            */
/* ------------------------------------------------------------------------- */

@Composable
fun ModuleListScreen(
    qualificationTitle: String,
    modules: List<Module>,
    busy: Boolean,
    online: Boolean,
    onOpenModule: (Module) -> Unit,
    onRetry: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val visible = modules.filter {
        query.isBlank() || it.title.contains(query.trim(), true) || it.code.contains(query.trim(), true)
    }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = Space.gutter)) {
            ScreenLead(qualificationTitle.ifBlank { "Modules" }, "Modules in this qualification.")
            Spacer(Modifier.height(Space.md))
            HubSearchField(query = query, onQueryChange = { query = it }, placeholder = "Search module or code", onClear = { query = "" })
            Spacer(Modifier.height(Space.md))
        }
        when {
            busy && modules.isEmpty() -> Centered { HubStatePanel(kind = HubStateKind.Loading, title = "Loading modules", message = "Fetching the catalogue…") }
            modules.isEmpty() && !online -> Centered(horizontal = true) {
                HubStatePanel(
                    kind = HubStateKind.Offline,
                    title = "You appear to be offline",
                    message = "The catalogue needs a connection. Reconnect and try again.",
                    actionLabel = "Try again",
                    onAction = onRetry
                )
            }
            modules.isEmpty() -> Centered(horizontal = true) {
                HubStatePanel(kind = HubStateKind.Empty, title = "No modules yet", message = "No modules are available for this qualification yet.")
            }
            visible.isEmpty() -> Centered(horizontal = true) {
                HubStatePanel(kind = HubStateKind.Empty, title = "No matches", message = "No module matches “${query.trim()}”.")
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, bottom = Space.xxl),
                verticalArrangement = Arrangement.spacedBy(Space.md)
            ) {
                items(visible, key = { it.id }) { m ->
                    val details = listOf(
                        m.code, m.credits?.let { "$it credits" }.orEmpty(),
                        m.nqfLevel?.let { "NQF $it" }.orEmpty(),
                        m.semester.takeIf { it.isNotBlank() }?.let { "Semester $it" }.orEmpty(),
                        if (!m.published) "Draft" else ""
                    ).filter { it.isNotBlank() }.joinToString(" · ")
                    CatalogueRow(
                        title = m.title,
                        subtitle = details,
                        icon = Icons.Filled.MenuBook,
                        actionLabel = "Open module ${m.code}",
                        onClick = { onOpenModule(m) }
                    )
                }
            }
        }
    }
}

/* ------------------------------------------------------------------------- */
/* Module record (detail)                                                     */
/* ------------------------------------------------------------------------- */

@Composable
fun ModuleRecordScreen(
    module: Module,
    documents: List<Document>?,
    busy: Boolean,
    online: Boolean,
    downloadProgress: Map<String, Pair<Long, Long>>,
    activeDownloads: Set<String>,
    canDownload: Boolean,
    onDownloadDocument: (Document) -> Unit,
    onOpenLink: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, top = Space.md, bottom = Space.xxl),
        verticalArrangement = Arrangement.spacedBy(Space.md)
    ) {
        item {
            HubSurface(color = Navy, border = null, radius = Radius.panel) {
                Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    if (module.code.isNotBlank()) HubBadge(text = module.code, color = Navy, background = PaleGold)
                    Text(module.title, style = MaterialTheme.typography.headlineSmall, color = androidx.compose.ui.graphics.Color.White)
                    if (module.description.isNotBlank()) {
                        Text(module.description, style = MaterialTheme.typography.bodyMedium, color = SoftGold)
                    }
                    val meta = listOf(
                        module.credits?.let { "$it credits" }.orEmpty(),
                        module.nqfLevel?.let { "NQF level $it" }.orEmpty(),
                        module.semester.takeIf { it.isNotBlank() }?.let { "Semester $it" }.orEmpty(),
                        module.academicYear?.let { "Academic year $it" }.orEmpty()
                    ).filter { it.isNotBlank() }.joinToString(" · ")
                    if (meta.isNotBlank()) Text(meta, style = MaterialTheme.typography.labelMedium, color = SoftGold)
                    if (module.officialUrl.isNotBlank()) {
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            androidx.compose.material3.Icon(Icons.Filled.OpenInNew, contentDescription = null, tint = Gold, modifier = Modifier.padding(end = Space.sm).height(16.dp))
                            Text(
                                "Open the official module page",
                                style = MaterialTheme.typography.labelLarge,
                                color = Gold,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(Radius.small))
                                    .clickable(onClickLabel = "Open the official module page", onClick = { onOpenLink(module.officialUrl) })
                                    .padding(horizontal = Space.xs, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
        item { SectionHeader(title = "Study materials", subtitle = "Documents published for this module") }
        when {
            documents == null && busy -> item {
                HubStatePanel(kind = HubStateKind.Loading, title = "Loading documents", message = "Fetching published study materials…", compact = true)
            }
            documents != null && documents.isEmpty() -> item {
                HubStatePanel(
                    kind = if (!online) HubStateKind.Offline else HubStateKind.Empty,
                    title = if (!online) "You appear to be offline" else "No documents yet",
                    message = if (!online) "Reconnect to load this module's documents." else "No documents are available for this module yet. You can request one from Student services.",
                    compact = true
                )
            }
            else -> items(MaterialCategories, key = { it }) { category ->
                val itemsForCategory = (documents ?: emptyList()).filter { it.category == category }
                if (itemsForCategory.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
                        Text(
                            category.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = AccentText,
                            fontWeight = FontWeight.ExtraBold
                        )
                        itemsForCategory.forEach { doc ->
                            DocumentRecordRow(
                                doc = doc,
                                progress = downloadProgress[doc.id],
                                active = doc.id in activeDownloads,
                                enabled = canDownload,
                                onDownload = { onDownloadDocument(doc) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DocumentRecordRow(
    doc: Document,
    progress: Pair<Long, Long>?,
    active: Boolean,
    enabled: Boolean,
    onDownload: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.card))
            .background(Surface)
            .border(androidx.compose.foundation.BorderStroke(1.dp, Hairline), RoundedCornerShape(Radius.card))
            .padding(Space.md)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Text(doc.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Navy)
            val details = listOf(
                doc.academicYear?.let { "Academic year $it" }.orEmpty(),
                doc.semester.takeIf { it.isNotBlank() }?.let { "Semester $it" }.orEmpty()
            ).filter { it.isNotBlank() }.joinToString(" · ")
            if (details.isNotBlank()) Text(details, style = MaterialTheme.typography.bodySmall, color = Muted)
            if (doc.description.isNotBlank()) Text(doc.description, style = MaterialTheme.typography.bodySmall, color = Muted, maxLines = 3)
            FileMetaRow("", progress, active)
            HubButton(
                label = if (active) "Downloading…" else "Download & open PDF",
                onClick = onDownload,
                enabled = enabled && !active
            )
        }
    }
}

/* ------------------------------------------------------------------------- */
/* Global search                                                              */
/* ------------------------------------------------------------------------- */

@Composable
fun SearchScreen(
    colleges: List<College>,
    qualifications: List<Qualification>,
    modules: List<Module>,
    driveFolders: List<DriveModuleFolder>,
    loaded: Boolean,
    busy: Boolean,
    online: Boolean,
    onOpenCollege: (College) -> Unit,
    onOpenQualification: (Qualification) -> Unit,
    onOpenModule: (Module) -> Unit,
    onOpenDriveFolder: (DriveModuleFolder) -> Unit,
    onRetry: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val term = query.trim()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, top = Space.md, bottom = Space.xxl),
        verticalArrangement = Arrangement.spacedBy(Space.md)
    ) {
        item {
            ScreenLead("Search", "Modules, codes, qualifications, colleges and study folders.")
            Spacer(Modifier.height(Space.md))
            HubSearchField(query = query, onQueryChange = { query = it }, placeholder = "What are you looking for?", onClear = { query = "" })
            Spacer(Modifier.height(Space.md))
        }
        if (term.isBlank()) {
            item {
                HubStatePanel(
                    kind = HubStateKind.Empty,
                    title = "Start typing to search",
                    message = "Search module codes (for example FOR3701), module names, qualifications, colleges and Drive study folders.",
                    compact = true
                )
            }
        } else if (!loaded) {
            item {
                HubStatePanel(
                    kind = if (!online) HubStateKind.Offline else HubStateKind.Loading,
                    title = if (!online) "You appear to be offline" else "Loading the catalogue",
                    message = if (!online) "Search needs the catalogue on your device. Reconnect and try again." else "Preparing the searchable catalogue…",
                    actionLabel = if (!online) "Try again" else null,
                    onAction = if (!online) onRetry else null,
                    compact = true
                )
            }
        } else {
            val foundColleges = colleges.filter { it.name.contains(term, true) }
            val foundQualifications = qualifications.filter { it.title.contains(term, true) || it.qualificationCode.contains(term, true) }
            val foundModules = modules.filter { it.title.contains(term, true) || it.code.contains(term, true) }.take(30)
            val foundFolders = driveFolders.filter { it.name.contains(term, true) }.take(20)

            if (foundColleges.isEmpty() && foundQualifications.isEmpty() && foundModules.isEmpty() && foundFolders.isEmpty() && !busy) {
                item {
                    HubStatePanel(
                        kind = HubStateKind.Empty,
                        title = "No results for “$term”",
                        message = "Try a shorter search term, a module code, or check the spelling.",
                        compact = true
                    )
                }
            }
            if (foundModules.isNotEmpty()) {
                item { SearchGroupTitle("MODULES") }
                items(foundModules, key = { "m-" + it.id }) { m ->
                    val parent = qualifications.firstOrNull { it.id == m.qualificationId }
                    CatalogueRow(
                        title = m.title,
                        subtitle = listOf(m.code, parent?.title.orEmpty()).filter { it.isNotBlank() }.joinToString(" · "),
                        icon = Icons.Filled.MenuBook,
                        actionLabel = "Open module ${m.title}",
                        onClick = { onOpenModule(m) }
                    )
                }
            }
            if (foundFolders.isNotEmpty()) {
                item { SearchGroupTitle("STUDY FOLDERS") }
                items(foundFolders, key = { "f-" + it.id }) { folder ->
                    CatalogueRow(
                        title = folder.name,
                        subtitle = "Study folder with learning materials",
                        icon = Icons.Filled.Description,
                        actionLabel = "Open folder ${folder.name}",
                        onClick = { onOpenDriveFolder(folder) }
                    )
                }
            }
            if (foundQualifications.isNotEmpty()) {
                item { SearchGroupTitle("QUALIFICATIONS") }
                items(foundQualifications.take(25), key = { "q-" + it.id }) { q ->
                    CatalogueRow(
                        title = q.title,
                        subtitle = listOf(q.qualificationCode, q.level).filter { it.isNotBlank() }.joinToString(" · "),
                        icon = Icons.Filled.MenuBook,
                        actionLabel = "View modules of ${q.title}",
                        onClick = { onOpenQualification(q) }
                    )
                }
            }
            if (foundColleges.isNotEmpty()) {
                item { SearchGroupTitle("COLLEGES") }
                items(foundColleges, key = { "c-" + it.id }) { c ->
                    CatalogueRow(
                        title = c.name,
                        subtitle = "Browse qualifications in this college.",
                        icon = Icons.Filled.School,
                        actionLabel = "Open college ${c.name}",
                        onClick = { onOpenCollege(c) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchGroupTitle(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.labelMedium,
        color = AccentText,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier.padding(top = Space.xs)
    )
}

@Composable
private fun Centered(horizontal: Boolean = false, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = if (horizontal) Space.gutter else Space.xxl),
        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
    ) { content() }
}
