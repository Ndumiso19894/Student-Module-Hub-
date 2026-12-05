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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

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
        query.isBlank() || smartSearchScore(query, listOf(it.title, it.code, it.description)) > 0
    }.sortedByDescending { smartSearchScore(query, listOf(it.title, it.code, it.description)) }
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
            HubSurface(color = Surface, border = Hairline, radius = Radius.panel) {
                Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    if (module.code.isNotBlank()) HubBadge(text = module.code, color = Blue, background = BlueMist)
                    Text(module.title, style = MaterialTheme.typography.headlineSmall, color = Navy)
                    if (module.description.isNotBlank()) {
                        Text(module.description, style = MaterialTheme.typography.bodyMedium, color = Muted)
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
                            androidx.compose.material3.Icon(Icons.Filled.OpenInNew, contentDescription = null, tint = Blue, modifier = Modifier.padding(end = Space.sm).height(16.dp))
                            Text(
                                "Open the official module page",
                                style = MaterialTheme.typography.labelLarge,
                                color = Blue,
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
        if (documents == null || documents.isNotEmpty() || !online) {
            item { SectionHeader(title = "Study materials", subtitle = "Documents published for this module") }
        }
        when {
            documents == null && busy -> item {
                HubStatePanel(kind = HubStateKind.Loading, title = "Loading documents", message = "Fetching published study materials…", compact = true)
            }
            documents != null && documents.isEmpty() && !online -> item {
                HubStatePanel(
                    kind = HubStateKind.Offline,
                    title = "You appear to be offline",
                    message = "Reconnect to load this module's documents.",
                    compact = true
                )
            }
            documents != null && documents.isEmpty() -> Unit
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
                label = if (active) "Downloading…" else "Choose folder & download",
                onClick = onDownload,
                enabled = enabled && !active
            )
        }
    }
}

/* ------------------------------------------------------------------------- */
/* Global search                                                              */
/* ------------------------------------------------------------------------- */

private fun normaliseSearchText(value: String): String =
    value.lowercase(java.util.Locale.ROOT)
        .replace(Regex("[^a-z0-9]+"), " ")
        .trim()
        .replace(Regex("\\s+"), " ")

internal fun smartSearchScore(query: String, fields: List<String>): Int {
    val q = normaliseSearchText(query)
    if (q.isBlank()) return 0
    val text = normaliseSearchText(fields.joinToString(" "))
    if (text.isBlank()) return 0
    val compactQuery = q.replace(" ", "")
    val compactText = text.replace(" ", "")
    if (text == q) return 1200
    if (fields.any { normaliseSearchText(it).replace(" ", "") == compactQuery }) return 1150
    if (text.contains(q)) return 980
    if (compactQuery.length >= 4 && compactText.contains(compactQuery)) return 940

    val tokens = q.split(" ").filter { it.length >= 2 }
    if (tokens.isEmpty()) return 0
    val aliases = mapOf(
        "exam" to listOf("examination", "assessment", "test"),
        "examination" to listOf("exam", "test", "assessment"),
        "test" to listOf("exam", "examination", "assessment"),
        "paper" to listOf("question", "examination", "exam"),
        "memo" to listOf("memorandum", "marking", "answers", "solutions"),
        "memorandum" to listOf("memo", "marking", "answers", "solutions"),
        "answer" to listOf("solution", "memo", "memorandum", "marking"),
        "past" to listOf("previous", "old", "archive"),
        "assignment" to listOf("task", "assessment", "tma"),
        "tutorial" to listOf("tut", "letter", "study"),
        "letter" to listOf("tutorial", "tut"),
        "guide" to listOf("manual", "tutorial", "learning", "study"),
        "notes" to listOf("lecture", "study", "summary"),
        "summary" to listOf("notes", "revision"),
        "textbook" to listOf("prescribed", "book", "reading"),
        "prescribed" to listOf("textbook", "book", "reading"),
        "pdf" to listOf("document", "file", "material")
    )
    val expanded = (tokens + tokens.flatMap { aliases[it].orEmpty() }).distinct()
    val words = text.split(" ").filter { it.isNotBlank() }
    fun matches(token: String): Boolean = words.any { it == token || it.startsWith(token) }
    val originalMatched = tokens.count(::matches)
    val expandedMatched = expanded.count(::matches)
    if (originalMatched == tokens.size) {
        val phraseBonus = if (words.joinToString(" ").contains(q)) 80 else 0
        return 760 + originalMatched * 22 + phraseBonus
    }
    if (originalMatched > 0) return 560 + originalMatched * 35 + expandedMatched * 5
    if (expandedMatched > 0) return 440 + expandedMatched * 24

    val fuzzy = tokens.count { token ->
        words.any { word ->
            val maxDistance = if (token.length >= 7) 2 else 1
            kotlin.math.abs(word.length - token.length) <= maxDistance &&
                editDistanceAtMostOneOrTwo(token, word, maxDistance)
        }
    }
    return if (fuzzy > 0) 260 + fuzzy * 24 else 0
}

private fun editDistanceAtMostOneOrTwo(a: String, b: String, limit: Int): Boolean {
    if (a == b) return true
    if (kotlin.math.abs(a.length - b.length) > limit) return false
    val previous = IntArray(b.length + 1) { it }
    val current = IntArray(b.length + 1)
    for (i in 1..a.length) {
        current[0] = i
        var rowMin = current[0]
        for (j in 1..b.length) {
            val cost = if (a[i - 1] == b[j - 1]) 0 else 1
            current[j] = minOf(current[j - 1] + 1, previous[j] + 1, previous[j - 1] + cost)
            rowMin = minOf(rowMin, current[j])
        }
        if (rowMin > limit) return false
        for (j in previous.indices) previous[j] = current[j]
    }
    return previous[b.length] <= limit
}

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
    onSearchDocuments: suspend (String) -> List<DocumentSearchResult>,
    onRetry: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var documentResults by androidx.compose.runtime.remember { mutableStateOf<List<DocumentSearchResult>>(emptyList()) }
    var documentsLoading by androidx.compose.runtime.remember { mutableStateOf(false) }
    var documentError by androidx.compose.runtime.remember { mutableStateOf("") }
    val term = query.trim()

    LaunchedEffect(term, loaded, online) {
        documentResults = emptyList()
        documentError = ""
        if (term.length < 2 || !loaded) {
            documentsLoading = false
        } else if (!online) {
            documentsLoading = false
            documentError = "Connect to the internet to search study-document titles."
        } else {
            documentsLoading = true
            delay(350)
            try {
                documentResults = onSearchDocuments(term)
            } catch (error: Exception) {
                documentError = error.message?.take(180).orEmpty().ifBlank { "Study documents could not be searched. Try again." }
            } finally {
                documentsLoading = false
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Space.gutter, end = Space.gutter, top = Space.md, bottom = Space.xxl),
        verticalArrangement = Arrangement.spacedBy(Space.md)
    ) {
        item {
            ScreenLead("Search", "Find modules, qualifications, colleges, study folders and individual documents.")
            Spacer(Modifier.height(Space.md))
            HubSearchField(query = query, onQueryChange = { query = it }, placeholder = "Search by topic, title, code or document type", onClear = { query = "" })
            Spacer(Modifier.height(Space.md))
        }
        if (term.isBlank()) {
            item {
                HubStatePanel(
                    kind = HubStateKind.Empty,
                    title = "Start typing to search",
                    message = "Try a module code, a topic, “past exam paper”, “memorandum”, “assignment” or part of a document title.",
                    compact = true
                )
            }
        } else if (!loaded) {
            item {
                HubStatePanel(
                    kind = if (!online) HubStateKind.Offline else HubStateKind.Loading,
                    title = if (!online) "You appear to be offline" else "Loading the catalogue",
                    message = if (!online) "Reconnect to search the catalogue and study documents." else "Preparing the searchable catalogue…",
                    actionLabel = if (!online) "Try again" else null,
                    onAction = if (!online) onRetry else null,
                    compact = true
                )
            }
        } else {
            val foundColleges = colleges.map { it to smartSearchScore(term, listOf(it.name)) }
                .filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }
            val foundQualifications = qualifications.map { it to smartSearchScore(term, listOf(it.title, it.qualificationCode, it.description)) }
                .filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }.take(25)
            val foundModules = modules.map { module ->
                val parent = qualifications.firstOrNull { it.id == module.qualificationId }
                module to smartSearchScore(term, listOf(module.title, module.code, module.description, parent?.title.orEmpty()))
            }.filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }.take(30)
            val foundFolders = driveFolders.map { it to smartSearchScore(term, listOf(it.name)) }
                .filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }.take(20)

            if (foundModules.isNotEmpty()) {
                item { SearchGroupTitle("MODULES") }
                items(foundModules, key = { "m-" + it.id }) { module ->
                    val parent = qualifications.firstOrNull { it.id == module.qualificationId }
                    CatalogueRow(
                        title = module.title,
                        subtitle = listOf(module.code, parent?.title.orEmpty()).filter { it.isNotBlank() }.joinToString(" · "),
                        icon = Icons.Filled.MenuBook,
                        actionLabel = "Open module ${module.title}",
                        onClick = { onOpenModule(module) }
                    )
                }
            }
            if (documentsLoading) {
                item {
                    HubStatePanel(kind = HubStateKind.Loading, title = "Searching study documents", message = "Checking document titles, descriptions, module codes and related terms.", compact = true)
                }
            }
            if (documentError.isNotBlank()) {
                item {
                    HubStatePanel(
                        kind = if (!online) HubStateKind.Offline else HubStateKind.Empty,
                        title = if (!online) "Study-document search needs a connection" else "Study-document search unavailable",
                        message = documentError,
                        compact = true
                    )
                }
            }
            if (documentResults.isNotEmpty()) {
                item { SearchGroupTitle("STUDY DOCUMENTS") }
                items(documentResults.take(40), key = { "d-" + it.id }) { document ->
                    val module = modules.firstOrNull { it.id == document.moduleId }
                    CatalogueRow(
                        title = document.title,
                        subtitle = listOf(
                            document.moduleCode,
                            document.moduleTitle,
                            document.category,
                            document.academicYear?.toString().orEmpty(),
                            document.semester.takeIf { it.isNotBlank() }?.let { "Semester $it" }.orEmpty()
                        ).filter { it.isNotBlank() }.joinToString(" · "),
                        icon = Icons.Filled.Description,
                        actionLabel = if (module != null) "Open ${document.title} in ${document.moduleCode}" else document.title,
                        onClick = { if (module != null) onOpenModule(module) }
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
                items(foundQualifications, key = { "q-" + it.id }) { qualification ->
                    CatalogueRow(
                        title = qualification.title,
                        subtitle = listOf(qualification.qualificationCode, qualification.level).filter { it.isNotBlank() }.joinToString(" · "),
                        icon = Icons.Filled.MenuBook,
                        actionLabel = "View modules of ${qualification.title}",
                        onClick = { onOpenQualification(qualification) }
                    )
                }
            }
            if (foundColleges.isNotEmpty()) {
                item { SearchGroupTitle("COLLEGES") }
                items(foundColleges, key = { "c-" + it.id }) { college ->
                    CatalogueRow(
                        title = college.name,
                        subtitle = "Browse qualifications in this college.",
                        icon = Icons.Filled.School,
                        actionLabel = "Open college ${college.name}",
                        onClick = { onOpenCollege(college) }
                    )
                }
            }
            if (foundColleges.isEmpty() && foundQualifications.isEmpty() && foundModules.isEmpty() &&
                foundFolders.isEmpty() && documentResults.isEmpty() && !documentsLoading && documentError.isBlank() && !busy
            ) {
                item {
                    HubStatePanel(
                        kind = HubStateKind.Empty,
                        title = "No results yet",
                        message = "We could not find a close match for “$term”. Try fewer words, a module code, or a different description.",
                        compact = true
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
