package org.studentmodulehub.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

/** Navigation is convenience only. All requests remain subject to database RLS. */
@Composable
fun AdminPanel(backend: Backend, onExit: () -> Unit) {
    var section by remember { mutableStateOf("menu") }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var qs by remember { mutableStateOf<List<Qualification>>(emptyList()) }
    var colleges by remember { mutableStateOf<List<College>>(emptyList()) }
    var ms by remember { mutableStateOf<List<Module>>(emptyList()) }
    var ds by remember { mutableStateOf<List<Document>>(emptyList()) }
    var students by remember { mutableStateOf<List<StudentAccount>>(emptyList()) }
    var driveFiles by remember { mutableStateOf<List<DrivePdf>>(emptyList()) }
    var driveFolders by remember { mutableStateOf<List<DriveModuleFolder>>(emptyList()) }
    var importCandidates by remember { mutableStateOf<List<DriveImportCandidate>>(emptyList()) }
    var importModules by remember { mutableStateOf<List<Module>>(emptyList()) }
    var telegramGroups by remember { mutableStateOf<List<TelegramGroup>>(emptyList()) }
    var telegramHistory by remember { mutableStateOf<List<TelegramGroup>>(emptyList()) }
    var telegramModules by remember { mutableStateOf<List<TelegramModuleRecord>>(emptyList()) }
    var telegramCandidates by remember { mutableStateOf<List<TelegramGroupCandidate>>(emptyList()) }
    var telegramBotMessages by remember { mutableStateOf<List<TelegramBotChatMessage>>(emptyList()) }
    var telegramBotInput by remember { mutableStateOf("") }
    var storageAccounts by remember { mutableStateOf<List<StorageAccount>>(emptyList()) }
    var storageDocuments by remember { mutableStateOf<List<StoredTelegramDocument>>(emptyList()) }
    var selectedModuleCodes by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedCandidateIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedTelegramIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingLeaveIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showLeaveDialog by remember { mutableStateOf(false) }
    var showCancelWorkflowDialog by remember { mutableStateOf(false) }
    var telegramControl by remember { mutableStateOf<TelegramCollectionControl?>(null) }
    var telegramWorkerOverview by remember { mutableStateOf<TelegramWorkerOverview?>(null) }
    var telegramTab by remember { mutableStateOf("search") }
    var showTelegramDiagnostics by remember { mutableStateOf(false) }
    var telegramModuleQuery by remember { mutableStateOf("") }
    var telegramCsvFileId by remember { mutableStateOf("") }
    var telegramModuleBatchSize by remember { mutableStateOf(2) }
    var lastAppliedTelegramSync by remember { mutableStateOf("") }
    var scanSummary by remember { mutableStateOf("") }
    var linkingDocument by remember { mutableStateOf<Document?>(null) }
    var featuredYoutubeUrl by remember { mutableStateOf("") }
    var bulkModuleLines by remember { mutableStateOf("") }
    var q by remember { mutableStateOf<Qualification?>(null) }
    var m by remember { mutableStateOf<Module?>(null) }
    var table by remember { mutableStateOf("") }
    var itemId by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }; var description by remember { mutableStateOf("") }; var code by remember { mutableStateOf("") }
    var published by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf("Other Study Materials") }
    var level by remember { mutableStateOf("") }
    var academicYear by remember { mutableStateOf("") }; var credits by remember { mutableStateOf("") }; var nqfLevel by remember { mutableStateOf("") }
    var semester by remember { mutableStateOf("") }; var officialUrl by remember { mutableStateOf("") }
    var parentId by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<Pair<String,String>?>(null) }
    val scope = rememberCoroutineScope()
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    fun job(block: suspend () -> Unit) {
        if (busy) return
        busy = true; notice = ""
        scope.launch { try { block() } catch (e: Exception) { notice = e.message?.takeIf { it.isNotBlank() } ?: "Action failed. Check permissions and connection." } finally { busy = false } }
    }
    suspend fun runTelegramWorkflow(mode: String, groupId: String? = null, scope: String = "all", moduleBatchSize: Int = 1) {
        backend.triggerTelegramWorkflow(mode, groupId, scope, moduleBatchSize = moduleBatchSize)
        telegramControl = backend.telegramCollectionControl()
    }
    LaunchedEffect(section) {
        if (section == "telegram") {
            var pollCycle = 0
            while (true) {
                try {
                    telegramControl = backend.telegramCollectionControl()
                    val phase = try { org.json.JSONObject(telegramControl?.progressJson ?: "{}").optString("phase") } catch (_: Exception) { "" }
                    val syncChanged = phase == "groups_refreshed" && !telegramControl?.lastGroupSyncAt.isNullOrBlank() && telegramControl?.lastGroupSyncAt != lastAppliedTelegramSync
                    telegramGroups = backend.telegramGroups()
                    if (syncChanged) {
                        selectedTelegramIds = telegramGroups.filter { it.selected }.map { it.chatId }.toSet()
                        lastAppliedTelegramSync = telegramControl?.lastGroupSyncAt.orEmpty()
                    }
                    if (telegramTab == "bot_chat") telegramBotMessages = backend.telegramBotChatMessages()
                    if (pollCycle % 6 == 0) {
                        telegramWorkerOverview = backend.telegramWorkerOverview()
                        telegramHistory = backend.telegramGroupHistory()
                        telegramModules = backend.telegramModuleCatalogue()
                        if (phase.startsWith("discover_") && phase.endsWith("_completed")) {
                            selectedModuleCodes = telegramModules.filter { it.selected }.map { it.code }.toSet()
                        }
                        telegramCandidates = backend.telegramGroupCandidates()
                    }
                } catch (_: Exception) { }
                pollCycle++
                delay(2500)
            }
        }
    }
    fun loadQualifications() { section = "qualifications"; job { colleges = backend.colleges(); qs = backend.qualifications() } }
    fun loadModules(qualification: Qualification) { q = qualification; section = "modules"; job { ms = backend.modules(qualification.id) } }
    fun loadDocuments(module: Module) { m = module; section = "documents"; job { ds = backend.documents(module.id) } }
    fun loadStorageManagement() { section = "storage"; job {
        storageAccounts = backend.storageAccounts()
        storageDocuments = backend.recentStoredTelegramDocuments()
    } }
    fun loadTelegramManager() { section = "telegram"; job {
        telegramGroups = backend.telegramGroups()
        telegramHistory = backend.telegramGroupHistory()
        telegramModules = backend.telegramModuleCatalogue()
        telegramCandidates = backend.telegramGroupCandidates()
        selectedTelegramIds = telegramGroups.filter { it.selected }.map { it.chatId }.toSet()
        selectedModuleCodes = telegramModules.filter { it.selected }.map { it.code }.toSet()
        selectedCandidateIds = telegramCandidates.filter { it.selected && Regex("""\[\s*100(?:\.0+)?\s*%\s*match\s*\]""", RegexOption.IGNORE_CASE).containsMatchIn(it.groupTitle) }.map { it.id }.toSet()
        telegramControl = backend.telegramCollectionControl()
        telegramCsvFileId = backend.telegramModuleCsvFileId()
        telegramWorkerOverview = backend.telegramWorkerOverview()
        lastAppliedTelegramSync = telegramControl?.lastGroupSyncAt.orEmpty()
    } }
    val context = LocalContext.current
    val csvPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) job {
            val csv = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: throw java.io.IOException("The selected CSV file could not be opened.")
            val imported = backend.importTelegramModuleCsv(csv)
            telegramModules = backend.telegramModuleCatalogue()
            selectedModuleCodes = telegramModules.filter { it.selected }.map { it.code }.toSet()
            notice = "Added $imported module requests. They are selected for the next search; the existing catalogue and search history were kept."
        }
    }
    fun edit(t: String, id: String?, name: String, desc: String, c: String, live: Boolean, parent: String, cat: String = "Other Study Materials", qualificationLevel: String = "", year: String = "", creditValue: String = "", nqf: String = "", sem: String = "", url: String = "") {
        table=t; itemId=id; title=name; description=desc; code=c; published=live; parentId=parent
        category=cat; level=qualificationLevel; academicYear=year; credits=creditValue; nqfLevel=nqf; semester=sem; officialUrl=url; notice=""; section="edit"
    }
    PageHeader("Administrator", "Catalogue and student management")
    if (notice.isNotBlank()) Notice(notice, true)
    if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Gold, trackColor = NavyMist)
    when(section) {
        "menu" -> {
            Text("STUDENT ADMINISTRATION", style=MaterialTheme.typography.labelLarge, color=MaterialTheme.colorScheme.primary)
            HubCard("Student accounts", "Review registered student profiles and account roles.", "Manage students") { section="students"; job { students = backend.students() } }

            Text("TELEGRAM CENTRE", style=MaterialTheme.typography.labelLarge, color=MaterialTheme.colorScheme.primary)
            HubCard("Telegram module manager", "Search UNISA module groups, review bot results, manage memberships and collect study documents.", "Open Telegram centre") { loadTelegramManager() }

            HubCard("Cloud storage", "Manage Google Drive and both MEGA accounts, automatic overflow and storage usage.", "Manage storage") { loadStorageManagement() }
            Text("STUDY CONTENT & LIBRARY", style=MaterialTheme.typography.labelLarge, color=MaterialTheme.colorScheme.primary)
            HubCard("Google Drive module folders", "Manage the Drive folders that supply student study materials.", "View module folders") { section="driveFolders"; job { driveFolders = backend.driveModuleFolders() } }
            HubCard("Module catalogue", "Add or manage colleges, qualifications and module records.", "Manage catalogue") { loadQualifications() }
            HubCard("Archived UNISA catalogue", "Review the preserved catalogue records that are hidden from student browsing.", "Open archive") { loadQualifications() }

            Text("MEDIA & COMMUNICATION", style=MaterialTheme.typography.labelLarge, color=MaterialTheme.colorScheme.primary)
            HubCard("PerfectZA YouTube", "Choose the featured video shown in the student video section.", "Manage videos") { section="youtube"; job { featuredYoutubeUrl = backend.youtubeFeaturedVideo() } }
            OutlinedButton(onClick=onExit, modifier=Modifier.fillMaxWidth()) { Text("Back to dashboard") }
        }
        "youtube" -> {
            PageHeader("PerfectZA YouTube", "Set the video highlighted for students. The latest uploads are shown automatically in the student video section.")
            OutlinedTextField(
                value=featuredYoutubeUrl,
                onValueChange={ featuredYoutubeUrl=it },
                label={ Text("Featured YouTube video URL") },
                placeholder={ Text("https://www.youtube.com/watch?v=...") },
                modifier=Modifier.fillMaxWidth(),
                singleLine=true,
                enabled=!busy
            )
            Text("Leave this field blank to remove the featured video. Students can still browse the latest uploads from @perfectza.", style=MaterialTheme.typography.bodySmall)
            Button(enabled=!busy, onClick={ job { backend.saveYoutubeFeaturedVideo(featuredYoutubeUrl); notice="Featured video saved." } }) { Text("Save featured video") }
            OutlinedButton(onClick={ section="menu" }) { Text("Back to administrator menu") }
        }
        "storage" -> {
            PageHeader("Cloud storage", "Manage Google Drive, MEGA1 and MEGA2 storage accounts.")
            Text(
                "New documents are stored in MEGA1 first, then MEGA2 when MEGA1 cannot fit the file while keeping its reserved space, and then the connected Google Drive accounts. Existing files are never moved.",
                style=MaterialTheme.typography.bodyMedium
            )
            Text(
                "Google Picker will ask you to select the exact folder shown. Access is limited to the folder you choose, and the collector will use it only for new study documents. Existing files are not moved.",
                style=MaterialTheme.typography.bodySmall
            )
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                OutlinedButton(enabled=!busy, onClick={ job {
                    storageAccounts = backend.storageAccounts()
                    storageDocuments = backend.recentStoredTelegramDocuments()
                } }) { Text("Refresh accounts and locations") }
            }

            val primaryAccount = storageAccounts.firstOrNull { it.isPrimary }
            if (primaryAccount != null) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        Text("PRIMARY · EXISTING DRIVE", style=MaterialTheme.typography.labelLarge, color=MaterialTheme.colorScheme.primary)
                        Text(primaryAccount.label, style=MaterialTheme.typography.titleMedium)
                        Text("Status: ${primaryAccount.status} · Priority: 1")
                        Text("Storage used: ${if (primaryAccount.totalBytes > 0L) String.format("%.2f / %.2f GB", primaryAccount.usedBytes / 1073741824.0, primaryAccount.totalBytes / 1073741824.0) else "Not checked yet"}")
                        Text("Available: ${if (primaryAccount.lastVerifiedAt.isNotBlank()) String.format("%.2f GB", primaryAccount.freeBytes / 1073741824.0) else "Not checked yet"}")
                        var reserveText by remember(primaryAccount.id, primaryAccount.reserveBytes) {
                            mutableStateOf(String.format("%.2f", primaryAccount.reserveBytes / 1073741824.0))
                        }
                        OutlinedTextField(value=reserveText, onValueChange={ reserveText=it }, label={ Text("Keep free (GB)") }, modifier=Modifier.fillMaxWidth(), singleLine=true, enabled=!busy)
                        Button(enabled=!busy, onClick={
                            job {
                                val gb = reserveText.toDoubleOrNull() ?: throw IllegalArgumentException("Enter a valid storage reserve in GB.")
                                require(gb in 0.0..100.0) { "Reserve must be between 0 and 100 GB." }
                                backend.updateStorageAccount(primaryAccount.id, 1, (gb * 1073741824.0).toLong(), true)
                                storageAccounts = backend.storageAccounts()
                                notice = "Primary Drive storage reserve saved."
                            }
                        }) { Text("Save primary reserve") }
                    }
                }
            }

            val extraDriveFolders = listOf(
                Triple("Additional Google Drive 2", "1SY1TA_jtdEvzxjn5qUX1tc6XALO_yNDV", "gdrive2:"),
                Triple("Additional Google Drive 3", "11F1HedcCPB6yxxfGPPfR38KEq9bIbuco", "gdrive3:")
            )
            extraDriveFolders.forEachIndexed { index, preset ->
                val account = storageAccounts.firstOrNull { it.folderId == preset.second }
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Text(preset.first, style=MaterialTheme.typography.titleMedium)
                        Text("Folder ID: ${preset.second}", style=MaterialTheme.typography.bodySmall)
                        if (account == null) {
                            Text("Not connected yet. Connect the Google account that owns this folder or has editor access.")
                            Button(enabled=!busy, onClick={
                                job {
                                    val url = backend.beginDriveAccountConnection(preset.second, preset.first, preset.third, index + 2, 1073741824L)
                                    uriHandler.openUri(url)
                                    storageAccounts = backend.storageAccounts()
                                    notice = "Google authorisation opened. Complete it in the browser, return here, then refresh accounts."
                                }
                            }) { Text("Connect Google Drive") }
                        } else {
                            Text("Status: ${account.status} · Priority: ${account.priority}")
                            if (account.email.isNotBlank()) Text("Google account: ${account.email}")
                            Text("Storage used: ${if (account.totalBytes > 0L) String.format("%.2f / %.2f GB", account.usedBytes / 1073741824.0, account.totalBytes / 1073741824.0) else "Not checked yet"}")
                            Text("Available: ${if (account.lastVerifiedAt.isNotBlank()) String.format("%.2f GB", account.freeBytes / 1073741824.0) else "Not checked yet"}")
                            var reserveText by remember(account.id, account.reserveBytes) { mutableStateOf(String.format("%.2f", account.reserveBytes / 1073741824.0)) }
                            var priorityText by remember(account.id, account.priority) { mutableStateOf(account.priority.toString()) }
                            var accountEnabled by remember(account.id, account.enabled) { mutableStateOf(account.enabled) }
                            OutlinedTextField(value=reserveText, onValueChange={ reserveText=it }, label={ Text("Keep free (GB)") }, modifier=Modifier.fillMaxWidth(), singleLine=true, enabled=!busy)
                            OutlinedTextField(value=priorityText, onValueChange={ priorityText=it }, label={ Text("Priority (2 or 3)") }, modifier=Modifier.fillMaxWidth(), singleLine=true, enabled=!busy)
                            Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                                Switch(checked=accountEnabled, onCheckedChange={ accountEnabled=it }, enabled=!busy && account.status=="connected")
                                Text(if(accountEnabled) "Use this account for automatic overflow" else "Account excluded from automatic storage")
                            }
                            if (account.lastUploadFileName.isNotBlank()) Text("Last stored file: ${account.lastUploadFileName}", style=MaterialTheme.typography.bodySmall)
                            if (account.lastError.isNotBlank()) Text(account.lastError, color=MaterialTheme.colorScheme.error, style=MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                Button(enabled=!busy, onClick={
                                    job {
                                        val gb = reserveText.toDoubleOrNull() ?: throw IllegalArgumentException("Enter a valid storage reserve in GB.")
                                        require(gb in 0.0..100.0) { "Reserve must be between 0 and 100 GB." }
                                        val priority = priorityText.toIntOrNull() ?: throw IllegalArgumentException("Priority must be 2 or 3.")
                                        require(priority in 2..3) { "Priority must be 2 or 3." }
                                        backend.updateStorageAccount(account.id, priority, (gb * 1073741824.0).toLong(), accountEnabled)
                                        storageAccounts = backend.storageAccounts()
                                        notice = "Drive storage settings saved."
                                    }
                                }) { Text("Save settings") }
                                OutlinedButton(enabled=!busy, onClick={
                                    job {
                                        val url = backend.beginDriveAccountConnection(preset.second, preset.first, preset.third, index + 2, account.reserveBytes)
                                        uriHandler.openUri(url)
                                        notice = "Google reauthorisation opened in the browser."
                                    }
                                }) { Text("Reconnect") }
                            }
                        }
                    }
                }
            }
            val megaAccounts = storageAccounts.filter { it.provider == "mega" }.sortedBy { it.priority }
            Text("MEGA CLOUD STORAGE", style=MaterialTheme.typography.labelLarge, color=MaterialTheme.colorScheme.primary)
            Text(
                "MEGA1 is used first. When it cannot fit the next document while keeping its reserve, new uploads automatically continue to MEGA2. Google Drive remains the next fallback. Existing files are never moved.",
                style=MaterialTheme.typography.bodySmall
            )
            if (megaAccounts.isEmpty()) {
                Text("No MEGA accounts are registered yet. Refresh after the collector verifies the MEGA accounts.", style=MaterialTheme.typography.bodySmall)
            } else {
                megaAccounts.forEach { account ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement=Arrangement.spacedBy(5.dp)) {
                            Text(account.label, style=MaterialTheme.typography.titleMedium)
                            if (account.email.isNotBlank()) Text("MEGA account: ${account.email}", style=MaterialTheme.typography.bodySmall)
                            Text("Status: ${account.status} · Priority: ${account.priority}")
                            Text("Storage used: ${if (account.totalBytes > 0L) String.format("%.2f / %.2f GB", account.usedBytes / 1073741824.0, account.totalBytes / 1073741824.0) else "Not checked yet"}")
                            Text("Available: ${if (account.lastVerifiedAt.isNotBlank()) String.format("%.2f GB", account.freeBytes / 1073741824.0) else "Not checked yet"}")
                            Text(if (account.enabled && account.status == "connected") "Included in automatic storage routing" else "Not currently available for automatic uploads",
                                color = if (account.enabled && account.status == "connected") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall)
                            if (account.lastUploadFileName.isNotBlank()) Text("Last stored file: ${account.lastUploadFileName}", style=MaterialTheme.typography.bodySmall)
                            if (account.lastError.isNotBlank()) Text(account.lastError, color=MaterialTheme.colorScheme.error, style=MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            Text("RECENT DOCUMENT LOCATIONS", style=MaterialTheme.typography.labelLarge, color=MaterialTheme.colorScheme.primary)
            Text("New uploads are recorded with their exact Drive account and folder. Existing files remain in the primary Drive and are not moved.")
            if (storageDocuments.isEmpty()) {
                Text("No multi-Drive upload records yet. Locations will appear here after the collector saves new documents.", style=MaterialTheme.typography.bodySmall)
            } else {
                storageDocuments.forEach { document ->
                    val destinationAccount = storageAccounts.firstOrNull { it.id == document.accountId }
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement=Arrangement.spacedBy(4.dp)) {
                            Text(document.fileName, style=MaterialTheme.typography.titleSmall)
                            Text("Account: ${destinationAccount?.label ?: "Google Drive"} · Status: ${document.status}")
                            Text(document.remotePath, style=MaterialTheme.typography.bodySmall)
                            Text("Size: ${if (document.sizeBytes > 0L) String.format("%.2f MB", document.sizeBytes / 1048576.0) else "Unknown"}", style=MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            OutlinedButton(enabled=!busy, onClick={ section="menu" }) { Text("Back to administrator menu") }
        }
        "driveFolders" -> {
            Text("Google Drive · Module folders", style=MaterialTheme.typography.titleLarge)
            Text("Create a folder directly inside the configured study library and name it with the module code, for example FOR3704. Put PDFs inside it. The app displays the folder and original PDF filenames automatically.")
            OutlinedButton(enabled=!busy, onClick={ job { driveFolders = backend.driveModuleFolders() } }) { Text("Refresh folders") }
            if (!busy && driveFolders.isEmpty()) Text("No module folders found in the configured Drive folder.")
            driveFolders.forEach { folder ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(folder.name, style=MaterialTheme.typography.titleMedium)
                        Text("Google Drive folder", style=MaterialTheme.typography.bodySmall)
                    }
                }
            }
            OutlinedButton(onClick={ section="menu" }) { Text("Back to administrator tools") }
        }
        "importer" -> {
            Text("Google Drive · Automatic material identification", style=MaterialTheme.typography.titleLarge)
            Text("The server checks this Drive folder and nested folders every 5 minutes, even when the app is closed. It identifies PDFs from their contents and uses Google Drive indexed OCR for scanned PDFs. High-confidence matches are added as unpublished materials; uncertain matches need review. Non-PDF files are inventoried but are not yet importable.")
            Button(enabled=!busy, onClick={
                job {
                    val result = backend.scanDriveMaterials(20)
                    scanSummary = "Scanned ${result.optInt("scanned")} new PDFs. ${result.optInt("remaining_unscanned")} remain. Found ${result.optInt("total_files_found")} files across ${result.optInt("folders_scanned")} folders; ${result.optInt("non_pdf_files")} non-PDF files are inventoried but not yet importable."
                    importCandidates = backend.driveImportQueue()
                    notice = scanSummary
                }
            }) { Text("Scan Drive now (up to 20 PDFs)") }
            OutlinedButton(enabled=!busy, onClick={ job { importCandidates = backend.driveImportQueue() } }) { Text("Refresh review queue") }
            if (scanSummary.isNotBlank()) Text(scanSummary, style=MaterialTheme.typography.bodyMedium)
            if (!busy && importCandidates.isEmpty()) Text("No scanned documents in the review queue yet.")
            importCandidates.forEach { item ->
                var selectedTitle by remember(item.id) { mutableStateOf(item.suggestedTitle) }
                var selectedModuleId by remember(item.id) { mutableStateOf(item.suggestedModuleId) }
                var selectedCategory by remember(item.id) { mutableStateOf(item.category) }
                var moduleMenu by remember(item.id) { mutableStateOf(false) }
                var categoryMenu by remember(item.id) { mutableStateOf(false) }
                val selectedModule = importModules.firstOrNull { it.id == selectedModuleId }
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Text(item.fileName, style=MaterialTheme.typography.titleMedium)
                        OutlinedTextField(value=selectedTitle, onValueChange={ selectedTitle=it }, label={ Text("Material title") }, modifier=Modifier.fillMaxWidth())
                        Text("Status: ${item.status} · Confidence: ${(item.confidence * 100).toInt()}%")
                        Text(if(item.moduleCode.isNotBlank()) "Suggested module: ${item.moduleCode} · ${item.moduleTitle}" else "No reliable module match. Select the correct module below.")
                        Text("Suggested category: ${item.category}")
                        Box {
                            OutlinedButton(enabled=!busy, onClick={ moduleMenu=true }) {
                                Text(selectedModule?.let { "${it.code} · ${it.title}" } ?: "Choose module")
                            }
                            DropdownMenu(expanded=moduleMenu, onDismissRequest={ moduleMenu=false }) {
                                importModules.forEach { option ->
                                    DropdownMenuItem(text={ Text("${option.code} · ${option.title}") }, onClick={ selectedModuleId=option.id; moduleMenu=false })
                                }
                            }
                        }
                        Box {
                            OutlinedButton(enabled=!busy, onClick={ categoryMenu=true }) { Text(selectedCategory) }
                            DropdownMenu(expanded=categoryMenu, onDismissRequest={ categoryMenu=false }) {
                                MaterialCategories.forEach { option ->
                                    DropdownMenuItem(text={ Text(option) }, onClick={ selectedCategory=option; categoryMenu=false })
                                }
                            }
                        }
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Button(enabled=!busy && selectedModuleId.isNotBlank() && item.status!="imported", onClick={
                                job {
                                    backend.approveDriveCandidate(item.id, selectedModuleId, selectedCategory, selectedTitle)
                                    importCandidates = backend.driveImportQueue()
                                    notice = "Imported as an unpublished material. You can publish it from the module's documents section."
                                }
                            }) { Text("Import material") }
                            TextButton(enabled=!busy && item.status!="imported", onClick={
                                job { backend.rejectDriveCandidate(item.id); importCandidates = backend.driveImportQueue() }
                            }) { Text("Reject") }
                        }
                    }
                }
            }
            OutlinedButton(enabled=!busy, onClick={ section="menu" }) { Text("Back to administrator menu") }
        }
        "telegram" -> {
            val workerBusy = telegramControl?.lastRunStatus in listOf("queued", "running")
            val visibleTelegramCandidates = telegramCandidates.filter {
                Regex("""\[\s*100(?:\.0+)?\s*%\s*match\s*\]""", RegexOption.IGNORE_CASE).containsMatchIn(it.groupTitle)
            }
            val activeTelegramGroups = try {
                val array = org.json.JSONObject(telegramControl?.progressJson ?: "{}").optJSONArray("active_groups")
                if (array == null) emptySet() else (0 until array.length()).map { array.optString(it) }.toSet()
            } catch (_: Exception) { emptySet<String>() }
            PageHeader("Telegram group manager", "Search module groups and collect documents in temporary batches. After each completed group, the app leaves it and removes its chat from your Telegram list.")
            Card(Modifier.fillMaxWidth(), shape=MaterialTheme.shapes.large) {
                Column(Modifier.padding(18.dp), verticalArrangement=Arrangement.spacedBy(7.dp)) {
                    Text("COLLECTOR STATUS", style=MaterialTheme.typography.labelMedium, color=MaterialTheme.colorScheme.primary)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(when (telegramControl?.lastRunStatus) {
                            "running" -> "Collection is running"
                            "queued" -> "Collection is queued"
                            "completed" -> "Last collection completed"
                            "completed_with_errors" -> "Last collection finished with errors"
                            "cancelled" -> "Workflow cancelled"
                            "paused" -> "Collection is paused"
                            else -> "Waiting for first collection"
                        }, style=MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                        HubBadge(
                            text = (telegramControl?.lastRunStatus ?: "waiting").replace("_", " ").uppercase(),
                            color = if (workerBusy) Teal else Muted,
                            background = if (workerBusy) TealMist else NavyMist
                        )
                    }
                    Text(if (telegramControl?.enabled == false) "Collection is paused. Pending jobs remain safely queued." else "Supabase manages the job queue; scheduled checks recover any pending work.")
                    if (telegramControl?.lastGroupSyncAt?.isNotBlank() == true) Text("Last group refresh: " + telegramControl!!.lastGroupSyncAt.take(16).replace("T", " "), style=MaterialTheme.typography.bodySmall)
                    if (telegramControl?.lastRunSummary?.isNotBlank() == true) Text(telegramControl!!.lastRunSummary, style=MaterialTheme.typography.bodySmall)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(enabled = !busy && !workerBusy && telegramControl?.enabled != false, onClick = {
                            job {
                                backend.triggerTelegramWorkflow("auto_pipeline", scope = "all")
                                telegramControl = backend.telegramCollectionControl()
                                notice = "Collection started. Pending modules will be processed using saved history and cursors."
                            }
                        }, modifier = Modifier.weight(1f)) { Text("Start collection") }
                        OutlinedButton(enabled = !busy && telegramControl?.enabled == true, onClick = {
                            job {
                                backend.setTelegramCollectionEnabled(false)
                                telegramControl = backend.telegramCollectionControl()
                                notice = "Collection paused. The queue and saved progress have been preserved."
                            }
                        }, modifier = Modifier.weight(1f)) { Text("Pause collection") }
                    }
                    if (telegramControl?.enabled == false) {
                        Button(
                            enabled = !busy && !workerBusy,
                            onClick = {
                                job {
                                    backend.resumeTelegramCollection()
                                    telegramControl = backend.telegramCollectionControl()
                                    notice = "Collection resume requested. The worker will continue from saved group cursors and skip files already recorded."
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Resume document collection") }
                    }
                    telegramWorkerOverview?.let { worker ->
                        Text("Supabase queue: ${worker.queuedJobs} waiting · ${worker.runningJobs} running", style=MaterialTheme.typography.bodySmall)
                        Text("Worker: ${worker.workerStatus.ifBlank { "not registered" }} · Telegram session: ${worker.sessionStatus.ifBlank { "unknown" }}", style=MaterialTheme.typography.bodySmall)
                        if (worker.lastHeartbeat.isNotBlank()) Text("Worker heartbeat: " + worker.lastHeartbeat.take(16).replace("T", " "), style=MaterialTheme.typography.labelSmall, color=Muted)
                    }
                    AnimatedVisibility(
                        visible = workerBusy,
                        enter = fadeIn() + slideInVertically { -it / 3 }
                    ) {
                        OutlinedButton(
                            enabled = !busy && telegramControl?.stopRequested != true,
                            onClick = { showCancelWorkflowDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Danger)
                        ) {
                            Text(if (telegramControl?.stopRequested == true) "Cancellation requested…" else "Cancel current process")
                        }
                    }
                    val liveProgress = remember(telegramControl?.progressJson) { try { org.json.JSONObject(telegramControl?.progressJson ?: "{}") } catch (_: Exception) { org.json.JSONObject() } }
                    val phase = liveProgress.optString("phase", "waiting")
                    val groupsTotal = liveProgress.optInt("groups_total", 0)
                    val groupsDone = liveProgress.optInt("groups_processed", 0)
                    val modulesTotal = liveProgress.optInt("modules_total", 0)
                    val modulesDone = liveProgress.optInt("modules_processed", 0)
                    val found = liveProgress.optInt("documents_found", 0)
                    val saved = liveProgress.optInt("downloaded", 0)
                    val skipped = liveProgress.optInt("skipped", 0)
                    val failed = liveProgress.optInt("failed", 0)
                    val groupsLeft = liveProgress.optInt("groups_left", 0)
                    val chatsDeleted = liveProgress.optInt("chats_deleted", 0)
                    val currentGroup = liveProgress.optString("current_group")
                    val currentFile = liveProgress.optString("current_file")
                    OutlinedButton(enabled = !busy, onClick = { showTelegramDiagnostics = !showTelegramDiagnostics }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (showTelegramDiagnostics) "Hide statistics & diagnostics" else "Statistics & diagnostics")
                    }
                    if (showTelegramDiagnostics) {
                        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("COLLECTION DIAGNOSTICS", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                Text("Modules: $modulesDone / $modulesTotal · Groups: $groupsDone / $groupsTotal")
                                Text("Documents: $found found · $saved saved · $skipped skipped · $failed failed")
                                Text("Queue: ${telegramWorkerOverview?.queuedJobs ?: 0} queued · ${telegramWorkerOverview?.runningJobs ?: 0} running · ${telegramWorkerOverview?.failedJobs ?: 0} failed")
                                Text("Worker: ${telegramWorkerOverview?.workerStatus ?: "unknown"} · Session: ${telegramWorkerOverview?.sessionStatus ?: "unknown"}")
                                Text("Heartbeat: ${telegramWorkerOverview?.lastHeartbeat?.ifBlank { "not received" } ?: "not received"}", style = MaterialTheme.typography.bodySmall)
                                if (!telegramWorkerOverview?.lastError.isNullOrBlank()) Text("Latest worker error: ${telegramWorkerOverview?.lastError}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                if (currentGroup.isNotBlank()) Text("Current group: $currentGroup", style = MaterialTheme.typography.bodySmall)
                                if (currentFile.isNotBlank()) Text("Current file: $currentFile", style = MaterialTheme.typography.bodySmall)
                                Text("Phase: $phase", style = MaterialTheme.typography.bodySmall)
                                Text("Last run: ${telegramControl?.lastRunSummary?.ifBlank { "No summary reported" } ?: "No summary reported"}", style = MaterialTheme.typography.bodySmall)
                                OutlinedButton(enabled = !busy, onClick = { job { telegramWorkerOverview = backend.telegramWorkerOverview(); telegramControl = backend.telegramCollectionControl() } }) { Text("Refresh diagnostics") }
                            }
                        }
                    }
                    val isModuleSearch = phase == "module_search"
                    val isGroupAccess = phase == "joining_groups" || phase == "leaving_groups"
                    val stageTitle = when {
                        isModuleSearch -> "Module discovery"
                        isGroupAccess && phase == "joining_groups" -> "Joining selected groups"
                        isGroupAccess -> "Exiting selected groups"
                        phase in setOf("starting", "scanning_group", "batch_checkpointed", "group_completed", "group_error", "group_paused") -> "Document collection"
                        phase == "pipeline_search_checkpoint" -> "Discovery checkpoint"
                        phase == "pipeline_exhausted" -> "Discovery complete"
                        phase.endsWith("_completed") -> phase.removeSuffix("_completed").replace("_", " ").replaceFirstChar { it.uppercase() }
                        else -> phase.replace("_", " ").replaceFirstChar { it.uppercase() }
                    }
                    val hasStageCounter = phase != "pipeline_search_checkpoint" && phase != "pipeline_exhausted"
                    val staleCompletedBatch = !isModuleSearch && !isGroupAccess &&
                        groupsTotal > 0 && groupsDone >= groupsTotal &&
                        currentGroup.isNotBlank() && phase in setOf("scanning_group", "batch_checkpointed")
                    val stageTotal = if (!hasStageCounter || staleCompletedBatch) 0 else if (isModuleSearch || isGroupAccess) modulesTotal else groupsTotal
                    val stageDone = if (isModuleSearch || isGroupAccess) modulesDone else groupsDone
                    if (phase != "waiting") {
                        Text("LIVE COLLECTION PROGRESS", style=MaterialTheme.typography.labelMedium, color=MaterialTheme.colorScheme.primary)
                        Text(stageTitle, style=MaterialTheme.typography.titleMedium)
                        Text("Current stage progress", style=MaterialTheme.typography.labelSmall, color=Muted)
                        if (stageTotal > 0) {
                            val targetProgress = (stageDone.toFloat() / stageTotal).coerceIn(0f, 1f)
                            val animatedProgress by animateFloatAsState(
                                targetValue = targetProgress,
                                animationSpec = tween(durationMillis = 450),
                                label = "telegram-stage-progress"
                            )
                            val percent = (animatedProgress * 100f).toInt()
                            LinearProgressIndicator(
                                progress = { animatedProgress },
                                modifier = Modifier.fillMaxWidth().height(9.dp),
                                color = Teal,
                                trackColor = TealMist
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    if (isModuleSearch) "Modules searched: $stageDone / $stageTotal"
                                    else if (isGroupAccess) "Groups processed: $stageDone / $stageTotal"
                                    else "Groups completed: $stageDone / $stageTotal",
                                    style=MaterialTheme.typography.labelMedium
                                )
                                Text("$percent%", style=MaterialTheme.typography.labelLarge, color=Teal)
                            }
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth().height(7.dp),
                                color = Teal,
                                trackColor = TealMist
                            )
                            Text(
                                if (staleCompletedBatch) "The previous batch is complete. A newly discovered group is now being processed."
                                else "This stage is running. The next measurable batch will appear here.",
                                style=MaterialTheme.typography.bodySmall,
                                color=Muted
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AdminMetric("FOUND", found.toString(), Modifier.weight(1f))
                            AdminMetric("SAVED", saved.toString(), Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AdminMetric("SKIPPED", skipped.toString(), Modifier.weight(1f))
                            AdminMetric("ERRORS", failed.toString(), Modifier.weight(1f))
                        }
                        if (groupsLeft > 0 || chatsDeleted > 0) Text("Groups exited: $groupsLeft · Telegram chats removed: $chatsDeleted")
                        if (currentGroup.isNotBlank()) Text("Current group: $currentGroup")
                        if (currentFile.isNotBlank()) Text("Current file: $currentFile", style=MaterialTheme.typography.bodySmall)
                        if (activeTelegramGroups.isNotEmpty()) Text("Active modules: " + activeTelegramGroups.joinToString(" · "), style=MaterialTheme.typography.bodySmall)
                        val progressUpdated = liveProgress.optString("updated_at")
                        if (progressUpdated.isNotBlank()) Text("Last activity: " + progressUpdated.take(16).replace("T", " "), style=MaterialTheme.typography.labelSmall, color=Muted)
                        if (telegramControl?.lastRunStartedAt?.isNotBlank() == true) Text("Run started: " + telegramControl!!.lastRunStartedAt.take(16).replace("T", " "), style=MaterialTheme.typography.labelSmall, color=Muted)
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected=telegramTab=="search", onClick={ telegramTab="search" }, label={ Text("Module Search") }, modifier=Modifier.weight(1f), enabled=!busy)
                    FilterChip(selected=telegramTab=="results", onClick={ telegramTab="results" }, label={ Text("Found Groups") }, modifier=Modifier.weight(1f), enabled=!busy)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected=telegramTab=="joined", onClick={ telegramTab="joined" }, label={ Text("Joined Groups") }, modifier=Modifier.weight(1f), enabled=!busy)
                    FilterChip(selected=telegramTab=="history", onClick={ telegramTab="history" }, label={ Text("History") }, modifier=Modifier.weight(1f), enabled=!busy)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected=telegramTab=="bot_chat", onClick={ telegramTab="bot_chat"; job { telegramBotMessages = backend.telegramBotChatMessages() } }, label={ Text("UnisaGroupsBot Chat") }, modifier=Modifier.fillMaxWidth(), enabled=!busy)
                }
            }
            if (telegramTab == "bot_chat") {
                Card(Modifier.fillMaxWidth(), shape=MaterialTheme.shapes.large) {
                    Column(Modifier.padding(12.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Text("UNISAGROUPSBOT", style=MaterialTheme.typography.labelLarge, color=MaterialTheme.colorScheme.primary)
                        Text("This is the connected Telegram bot conversation. Automatic CSV batch searches also appear here. Use /search MODULECODE only when you want an additional manual lookup.")
                        OutlinedButton(enabled=!busy && !workerBusy, onClick={ job { telegramBotMessages = backend.telegramBotChatMessages() } }) { Text("Refresh conversation") }
                        if (telegramBotMessages.isEmpty()) Text("No bot messages yet. Run the automatic CSV batch search or send a bot command below.")
                        telegramBotMessages.forEach { message ->
                            Card(Modifier.fillMaxWidth(), colors=CardDefaults.cardColors(containerColor=if (message.direction=="user") MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant)) {
                                Column(Modifier.padding(10.dp), verticalArrangement=Arrangement.spacedBy(5.dp)) {
                                    Text(if (message.direction=="user") "YOU" else "UNISAGROUPSBOT", style=MaterialTheme.typography.labelSmall)
                                    Text(message.text, style=MaterialTheme.typography.bodyMedium)
                                    message.buttons.forEach { button ->
                                        when (button.type) {
                                            "url" -> TextButton(enabled=button.url.startsWith("https://") || button.url.startsWith("http://"), onClick={ if (button.url.isNotBlank()) uriHandler.openUri(button.url) }) { Text(button.text.ifBlank { "Open link" }) }
                                            "callback" -> TextButton(enabled=!busy && !workerBusy, onClick={
                                                job {
                                                    backend.triggerTelegramWorkflow("bot_chat_click", botChatMessageId=message.messageId, botChatButtonRow=button.row, botChatButtonCol=button.col)
                                                    notice="Bot button selected. Waiting for its response."
                                                }
                                            }) { Text(button.text) }
                                            else -> Text(button.text, style=MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                        OutlinedTextField(value=telegramBotInput, onValueChange={ telegramBotInput=it }, modifier=Modifier.fillMaxWidth(), label={ Text("Message UnisaGroupsBot") }, placeholder={ Text("/search AED3701") }, enabled=!busy && !workerBusy, singleLine=true)
                        Button(enabled=!busy && !workerBusy && telegramBotInput.isNotBlank(), onClick={
                            val outgoing=telegramBotInput.trim()
                            job {
                                backend.triggerTelegramWorkflow("bot_chat_send", botChatText=outgoing)
                                telegramBotInput=""
                                notice="Message sent to UnisaGroupsBot. Waiting for the reply."
                            }
                        }, modifier=Modifier.fillMaxWidth()) { Text("Send to bot") }
                    }
                }
            }
            if (telegramTab == "search") {
            Card(Modifier.fillMaxWidth(), shape=MaterialTheme.shapes.large) {
                Column(Modifier.padding(16.dp), verticalArrangement=Arrangement.spacedBy(9.dp)) {
                    Text("MODULE CATALOGUE", style=MaterialTheme.typography.labelLarge, color=MaterialTheme.colorScheme.primary)
                    Text("Choose a Google Drive CSV source, or import a request CSV from your phone. Request CSV imports add selected modules without replacing the main catalogue or its search history.")
                    OutlinedTextField(
                        value = telegramModuleQuery,
                        onValueChange = { telegramModuleQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Find a module by code or name") },
                        enabled = !busy && !workerBusy
                    )
                    OutlinedTextField(
                        value = telegramCsvFileId,
                        onValueChange = { telegramCsvFileId = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Google Drive CSV file ID or sharing link") },
                        placeholder = { Text("Paste the Google Drive CSV link or file ID") },
                        supportingText = { Text("Leave blank to use the existing default Drive catalogue file.") },
                        enabled = !busy && !workerBusy
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            enabled = !busy && !workerBusy && telegramCsvFileId.isNotBlank(),
                            onClick = {
                                job {
                                    telegramCsvFileId = backend.saveTelegramModuleCsvFileId(telegramCsvFileId)
                                    notice = "Google Drive CSV source saved."
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Save Drive CSV") }
                        OutlinedButton(
                            enabled = !busy && !workerBusy,
                            onClick = {
                                job {
                                    if (telegramCsvFileId.isNotBlank()) {
                                        telegramCsvFileId = backend.saveTelegramModuleCsvFileId(telegramCsvFileId)
                                    }
                                    runTelegramWorkflow("catalogue")
                                    notice = "Loading the configured Google Drive CSV. The module catalogue will refresh when processing finishes."
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Load Drive CSV") }
                    }
                    OutlinedButton(
                        enabled = !busy && !workerBusy,
                        onClick = { csvPicker.launch(arrayOf("text/*", "application/vnd.ms-excel", "application/csv")) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Import Request CSV from phone") }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        Button(enabled=!busy && !workerBusy, onClick={
                            job {
                                runTelegramWorkflow("discover_all")
                                notice="Searching the next batch of up to 10 pending modules from the Google Drive CSV."
                            }
                        }, modifier=Modifier.weight(1f)) { Text("Search Next Batch (10)") }
                        OutlinedButton(enabled=!busy && !workerBusy && selectedModuleCodes.isNotEmpty(), onClick={
                            job {
                                backend.saveTelegramModuleSelection(selectedModuleCodes)
                                runTelegramWorkflow("discover_selected", scope="selected")
                                notice="Searching ${selectedModuleCodes.size} selected modules in the background."
                            }
                        }, modifier=Modifier.weight(1f)) { Text("Search Selected") }
                    }
                    Text("MODULES PER AUTOMATIC BATCH", style=MaterialTheme.typography.labelMedium)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = telegramModuleBatchSize == 1, onClick = { telegramModuleBatchSize = 1 }, enabled = !busy && !workerBusy)
                            Text("1 module")
                        }
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = telegramModuleBatchSize == 2, onClick = { telegramModuleBatchSize = 2 }, enabled = !busy && !workerBusy)
                            Text("2 modules")
                        }
                    }
                    Text("Two groups are joined per batch. To protect the single Telegram session, their document scans run one after the other.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(enabled=!busy && !workerBusy && telegramControl?.enabled != false, onClick={
                        job {
                            runTelegramWorkflow("auto_pipeline", scope="all", moduleBatchSize=telegramModuleBatchSize)
                            notice="Automatic module pipeline started. It will join and process up to ${telegramModuleBatchSize} modules per batch, download eligible documents, and leave app-joined groups after processing."
                        }
                    }, modifier=Modifier.fillMaxWidth()) { Text("Start Automatic Module Pipeline · $telegramModuleBatchSize") }
                    if (telegramModules.isNotEmpty()) {
                        Text("MODULES · ${telegramModules.size} · SELECTED ${selectedModuleCodes.size}", style=MaterialTheme.typography.labelMedium)
                        Text("CSV module codes are processed automatically in batches of 10. Each batch resumes from the remaining pending modules; you do not need to enter module codes.")
                        telegramModules.filter { module -> module.code.contains(telegramModuleQuery.trim(), true) || module.name.contains(telegramModuleQuery.trim(), true) }.forEach { module ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                                Checkbox(
                                    checked=selectedModuleCodes.contains(module.code),
                                    onCheckedChange={ checked ->
                                        selectedModuleCodes = if (checked) selectedModuleCodes + module.code else selectedModuleCodes - module.code
                                    },
                                    enabled=!busy && !workerBusy
                                )
                                Column(Modifier.weight(1f)) {
                                    Text("${module.code} · ${module.name.ifBlank { "Module title not supplied" }}", style=MaterialTheme.typography.bodyMedium)
                                    Text("Search: ${module.searchStatus.replace("_", " ")} · Attempts: ${module.searchAttempts}", style=MaterialTheme.typography.labelSmall)
                                    if (module.lastError.isNotBlank()) Text(module.lastError, color=MaterialTheme.colorScheme.error, style=MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    } else {
                        Text("The module catalogue has not been loaded yet. Load the Drive CSV or import a CSV file.", style=MaterialTheme.typography.bodySmall)
                    }
                }
            }
            }
            if (telegramTab == "results") {
            Card(Modifier.fillMaxWidth(), shape=MaterialTheme.shapes.large) {
                Column(Modifier.padding(16.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text("DISCOVERED GROUPS", style=MaterialTheme.typography.labelLarge, color=MaterialTheme.colorScheme.primary)
                    Text("Review every matching result. Select the groups you want, then confirm joining. Multiple groups for one module are supported.")
                    Text("SELECTED GROUPS · ${selectedCandidateIds.intersect(visibleTelegramCandidates.map { it.id }.toSet()).size}", style=MaterialTheme.typography.labelMedium)
                    if (visibleTelegramCandidates.isEmpty()) {
                        Text("No exact 100% matches found yet. Lower-confidence suggestions are hidden.")
                    }
                    visibleTelegramCandidates.forEach { candidate ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                            Checkbox(
                                checked=selectedCandidateIds.contains(candidate.id),
                                onCheckedChange={ checked ->
                                    selectedCandidateIds = if (checked) selectedCandidateIds + candidate.id else selectedCandidateIds - candidate.id
                                },
                                enabled=!busy && !workerBusy && candidate.linkStatus == "found" && candidate.membershipStatus != "join_request_pending"
                            )
                            Column(Modifier.weight(1f), verticalArrangement=Arrangement.spacedBy(2.dp)) {
                                Text("${candidate.moduleCode} · ${candidate.groupTitle}", style=MaterialTheme.typography.titleSmall)
                                Text("Link: ${candidate.linkStatus.replace("_", " ")} · Membership: ${candidate.membershipStatus.replace("_", " ")}", style=MaterialTheme.typography.bodySmall)
                                if (candidate.membershipOrigin.isNotBlank()) Text("Membership origin: ${candidate.membershipOrigin.replace("_", " ")}", style=MaterialTheme.typography.labelSmall)
                                TextButton(onClick = { uriHandler.openUri(candidate.inviteLink) }, enabled = candidate.inviteLink.startsWith("https://")) { Text("Open group link") }
                                if (candidate.lastError.isNotBlank()) Text(candidate.lastError, color=MaterialTheme.colorScheme.error, style=MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Button(enabled=!busy && !workerBusy && selectedCandidateIds.isNotEmpty(), onClick={
                        job {
                            backend.saveTelegramCandidateSelection(selectedCandidateIds)
                            runTelegramWorkflow("join")
                            selectedCandidateIds = emptySet()
                            notice="Selected groups are being joined and verified. Groups newly joined by the app will be exited and removed from your Telegram chat list; groups you already belonged to will be preserved."
                        }
                    }, modifier=Modifier.fillMaxWidth()) { Text("Join, Verify & Clean Selected Groups") }
                    OutlinedButton(enabled=!busy && !workerBusy && telegramControl?.enabled != false && selectedCandidateIds.isNotEmpty(), onClick={
                        job {
                            backend.saveTelegramCandidateSelection(selectedCandidateIds)
                            runTelegramWorkflow("download_candidates")
                            notice="Selected module groups are being processed in batches of 10. After each completed group, the app will leave it and remove its chat from your Telegram list. Groups you belonged to before this run will be preserved."
                        }
                    }, modifier=Modifier.fillMaxWidth()) { Text("Download Selected Module Documents") }
                }
            }
            }
            if (telegramTab == "joined") {
            if (showLeaveDialog) {
                val pendingGroups = telegramGroups.filter { it.chatId in pendingLeaveIds }
                val notDownloaded = pendingGroups.filter { !it.hasDownloadedDocuments }
                AlertDialog(
                    onDismissRequest={ showLeaveDialog=false; pendingLeaveIds=emptySet() },
                    title={ Text("Exit Telegram groups?") },
                    text={
                        Text(if (notDownloaded.isNotEmpty()) {
                            "${notDownloaded.size} selected group(s) have no completed document download recorded. You can still leave, but you may lose access to their study materials. Continue?"
                        } else {
                            "You are about to leave ${pendingLeaveIds.size} selected Telegram group(s). This will not delete files already saved in Google Drive. Continue?"
                        })
                    },
                    confirmButton={
                        TextButton(enabled=!busy && !workerBusy, onClick={
                            val ids = pendingLeaveIds
                            showLeaveDialog=false
                            job {
                                backend.saveTelegramGroupSelection(ids)
                                runTelegramWorkflow("leave")
                                selectedTelegramIds = emptySet()
                                pendingLeaveIds = emptySet()
                                notice="Exit request sent for ${ids.size} selected group(s). The app will update their status when Telegram confirms."
                            }
                        }) { Text("Confirm Exit") }
                    },
                    dismissButton={ TextButton(onClick={ showLeaveDialog=false; pendingLeaveIds=emptySet() }) { Text("Cancel") } }
                )
            }
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp), modifier=Modifier.fillMaxWidth()) {
                OutlinedButton(enabled=!busy && !workerBusy, onClick={ job { runTelegramWorkflow("refresh"); notice="Telegram group refresh started. This screen will update as the groups are fetched." } }, modifier=Modifier.weight(1f)) { Text("Refresh Groups") }
                OutlinedButton(enabled=!busy && !workerBusy, onClick={ job { val wasEnabled=telegramControl?.enabled != false; backend.setTelegramCollectionEnabled(!wasEnabled); telegramControl=backend.telegramCollectionControl(); notice=if(wasEnabled) "Collection paused. A current run will finish safely." else "Collection enabled." } }, modifier=Modifier.weight(1f)) { Text(if(telegramControl?.enabled == false) "Resume" else "Pause") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                OutlinedButton(enabled=!busy && !workerBusy && telegramGroups.any { it.active }, onClick={ selectedTelegramIds=telegramGroups.filter { it.active }.map { it.chatId }.toSet() }, modifier=Modifier.weight(1f)) { Text("Select all active") }
                OutlinedButton(enabled=!busy && !workerBusy && selectedTelegramIds.isNotEmpty(), onClick={ selectedTelegramIds=emptySet() }, modifier=Modifier.weight(1f)) { Text("Clear selection") }
            }
            Text("SELECTED MODULE GROUPS · ${selectedTelegramIds.size}", style=MaterialTheme.typography.labelLarge, color=MaterialTheme.colorScheme.primary)
            Text("Choose several module groups or select all active groups. Press the bulk download button below to collect their available document history in one run. Downloads are saved directly inside the main Student Module Hub Google Drive folder, organised by Telegram group and material category. Duplicates are skipped.", style=MaterialTheme.typography.bodySmall)
            if (!busy && telegramGroups.isEmpty()) Text("No groups found yet. The collector must complete a run before the group list can be populated.")
            telegramGroups.forEach { group ->
                Card(Modifier.fillMaxWidth(), shape=MaterialTheme.shapes.medium) {
                    Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                        Checkbox(checked=selectedTelegramIds.contains(group.chatId), onCheckedChange={ checked -> selectedTelegramIds=if(checked) selectedTelegramIds+group.chatId else selectedTelegramIds-group.chatId }, enabled=!busy && !workerBusy)
                        Column(Modifier.weight(1f), verticalArrangement=Arrangement.spacedBy(3.dp)) {
                            Text(group.title, style=MaterialTheme.typography.titleMedium)
                            Text("Membership: ${group.membershipOrigin.replace("_", " ")} · Status: ${group.scanStatus}", style=MaterialTheme.typography.bodySmall)
                            Text("Documents downloaded previously: ${if (group.hasDownloadedDocuments) "Yes" else "Not yet"} · Last run: ${group.documentsDownloaded}", style=MaterialTheme.typography.bodySmall)
                            if(group.lastError.isNotBlank()) Text(group.lastError, style=MaterialTheme.typography.bodySmall, color=MaterialTheme.colorScheme.error)
                            if (telegramControl?.lastRunStatus == "running" && activeTelegramGroups.contains(group.title)) {
                                Text("Currently collecting this module", color=MaterialTheme.colorScheme.primary, style=MaterialTheme.typography.labelMedium)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                Button(
                                    enabled=!busy && !workerBusy && telegramControl?.enabled != false && group.scanStatus !in listOf("scanning", "paused"),
                                    onClick={ job { runTelegramWorkflow("download", group.chatId); notice="Download started for ${group.title}. Other groups are not included in this individual run." } },
                                    modifier=Modifier.weight(1f)
                                ) { Text("Download") }
                                OutlinedButton(
                                    enabled=!busy && group.scanStatus == "scanning",
                                    onClick={ job { backend.setTelegramGroupPaused(group.chatId, true); notice="Pause requested for ${group.title}. It will stop safely after the current file." } },
                                    modifier=Modifier.weight(1f)
                                ) { Text("Pause") }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    enabled=!busy && !workerBusy && telegramControl?.enabled != false && group.scanStatus == "paused",
                                    onClick={ job { backend.setTelegramGroupPaused(group.chatId, false); runTelegramWorkflow("download", group.chatId); notice="Resumed ${group.title} from its saved position." } },
                                    modifier=Modifier.weight(1f)
                                ) { Text("Resume") }
                                OutlinedButton(
                                    enabled=!busy && group.scanStatus == "scanning",
                                    onClick={ job { backend.cancelTelegramGroup(group.chatId); notice="Cancellation requested for ${group.title}. Other selected modules will continue." } },
                                    modifier=Modifier.weight(1f)
                                ) { Text("Cancel") }
                                OutlinedButton(
                                    enabled=!busy && !workerBusy,
                                    onClick={ pendingLeaveIds=setOf(group.chatId); showLeaveDialog=true },
                                    modifier=Modifier.weight(1f)
                                ) { Text("Exit Group") }
                            }
                        }
                    }
                }
            }
            Button(enabled=!busy && !workerBusy && telegramGroups.isNotEmpty(), onClick={ job { backend.saveTelegramGroupSelection(selectedTelegramIds); telegramGroups=backend.telegramGroups(); selectedTelegramIds=telegramGroups.filter { it.selected }.map { it.chatId }.toSet(); notice="Your group selection has been saved." } }, modifier=Modifier.fillMaxWidth()) { Text("Save selected groups") }
            Button(enabled=!busy && !workerBusy && telegramControl?.enabled != false && selectedTelegramIds.isNotEmpty(), onClick={ job { backend.saveTelegramGroupSelection(selectedTelegramIds); runTelegramWorkflow("download"); notice="Bulk download started for ${selectedTelegramIds.size} selected Telegram groups. Files will be saved in Google Drive; live progress will appear above." } }, modifier=Modifier.fillMaxWidth()) { Text("Download all selected files to Google Drive") }
            OutlinedButton(
                enabled=!busy && !workerBusy && selectedTelegramIds.isNotEmpty(),
                onClick={
                    job {
                        backend.setTelegramCollectionEnabled(true)
                        backend.saveTelegramGroupSelection(selectedTelegramIds)
                        runTelegramWorkflow("backfill")
                        notice="Full document-history backfill started for ${selectedTelegramIds.size} selected joined groups. Existing memberships are preserved and duplicate files are skipped."
                    }
                },
                modifier=Modifier.fillMaxWidth()
            ) { Text("Download full history for selected groups") }
            OutlinedButton(enabled=!busy && !workerBusy && telegramGroups.isNotEmpty() && telegramControl?.enabled != false, onClick={ job { val allIds=telegramGroups.map { it.chatId }.toSet(); backend.saveTelegramGroupSelection(allIds); runTelegramWorkflow("download"); notice="Download started for all joined groups." } }, modifier=Modifier.fillMaxWidth()) { Text("Download All Joined Groups") }
            OutlinedButton(enabled=!busy && !workerBusy && selectedTelegramIds.isNotEmpty(), onClick={ pendingLeaveIds=selectedTelegramIds; showLeaveDialog=true }, modifier=Modifier.fillMaxWidth()) { Text("Exit Selected Groups") }
            }
            if (telegramTab == "history") {
            if (telegramHistory.isNotEmpty()) {
                Card(Modifier.fillMaxWidth(), shape=MaterialTheme.shapes.large) {
                    Column(Modifier.padding(16.dp), verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        Text("GROUP HISTORY · " + telegramHistory.size, style=MaterialTheme.typography.labelLarge, color=MaterialTheme.colorScheme.primary)
                        telegramHistory.forEach { oldGroup ->
                            Text(oldGroup.title, style=MaterialTheme.typography.titleSmall)
                            Text("Membership: " + oldGroup.membershipOrigin.replace("_", " ") + " · Left: " + oldGroup.leftAt.take(16).replace("T", " "), style=MaterialTheme.typography.bodySmall)
                            if (oldGroup.lifecycleStatus != "not_started") {
                                Text(when (oldGroup.lifecycleStatus) {
                                    "chat_deleted" -> "Telegram chat: removed automatically" + oldGroup.chatDeletedAt.takeIf { it.isNotBlank() }?.let { " · " + it.take(16).replace("T", " ") }.orEmpty()
                                    "chat_delete_failed" -> "Telegram chat: removal failed"
                                    "exit_failed" -> "Telegram group: exit failed"
                                    "preserved_pre_existing" -> "Telegram chat: kept because membership existed before collection"
                                    "left" -> "Telegram group: exited; chat removal not yet confirmed"
                                    else -> "Telegram cleanup: " + oldGroup.lifecycleStatus.replace("_", " ")
                                }, style=MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
            }
            OutlinedButton(enabled=!busy, onClick={ section="menu" }) { Text("Back to administrator tools") }
        }
        "students" -> {
            Text("Student accounts", style=MaterialTheme.typography.titleLarge)
            Text("Read-only: role changes and account suspension are not available here.")
            if (!busy && students.isEmpty()) Text("No registered profiles found.")
            students.forEach { user -> Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) { Text(user.name.ifBlank { "Unnamed account" }); Text("Role: ${user.role}"); Text("ID: ${user.id}", style=MaterialTheme.typography.bodySmall); Text("Created: ${user.createdAt.take(10)}", style=MaterialTheme.typography.bodySmall) } } }
            OutlinedButton(onClick={ section="menu" }) { Text("Back") }
        }
        "qualifications" -> {
            Text("Qualifications", style=MaterialTheme.typography.titleLarge)
            Button(enabled=!busy, onClick={ edit("qualifications", null, "", "", "", false, colleges.firstOrNull()?.id.orEmpty()) }) { Text("Add qualification") }
            if (!busy && qs.isEmpty()) Text("No qualifications yet.")
            qs.forEach { item -> Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
                Text(item.title, style=MaterialTheme.typography.titleMedium); Text(listOf(item.qualificationCode, item.level, colleges.firstOrNull { it.id == item.collegeId }?.name.orEmpty()).filter { it.isNotBlank() }.joinToString(" · ")); Text(if(item.published) "Published" else "Draft")
                Row { TextButton(enabled=!busy, onClick={ edit("qualifications", item.id, item.title, item.description, item.qualificationCode, item.published, item.collegeId, qualificationLevel=item.level, year=item.academicYear?.toString().orEmpty(), url=item.officialUrl) }) { Text("Edit") }; TextButton(enabled=!busy, onClick={ loadModules(item) }) { Text("Modules") }; TextButton(enabled=!busy, onClick={ pendingDelete="qualifications" to item.id }) { Text("Delete") } }
            } } }
            OutlinedButton(onClick={ section="menu" }) { Text("Back") }
        }
        "modules" -> {
            Text("Modules · ${q?.title}", style=MaterialTheme.typography.titleLarge)
            Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Button(enabled=!busy, onClick={ edit("modules", null, "", "", "", false, q!!.id) }, modifier=Modifier.weight(1f)) { Text("Add module") }
                OutlinedButton(enabled=!busy, onClick={ bulkModuleLines=""; section="bulkModules" }, modifier=Modifier.weight(1f)) { Text("Bulk add 3+") }
            }
            if (!busy && ms.isEmpty()) Text("No modules yet.")
            ms.forEach { item -> Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
                Text(item.title, style=MaterialTheme.typography.titleMedium); Text("${item.code} · ${if(item.published) "Published" else "Draft"}")
                Row { TextButton(enabled=!busy, onClick={ edit("modules", item.id, item.title, item.description, item.code, item.published, q!!.id, year=item.academicYear?.toString().orEmpty(), creditValue=item.credits?.toString().orEmpty(), nqf=item.nqfLevel?.toString().orEmpty(), sem=item.semester, url=item.officialUrl) }) { Text("Edit") }; TextButton(enabled=!busy, onClick={ loadDocuments(item) }) { Text("Documents") }; TextButton(enabled=!busy, onClick={ pendingDelete="modules" to item.id }) { Text("Delete") } }
            } } }
            OutlinedButton(onClick={ loadQualifications() }) { Text("Back") }
        }
        "bulkModules" -> {
            Text("Bulk module upload", style=MaterialTheme.typography.titleLarge)
            Text("Qualification: ${q?.title.orEmpty()}")
            Text("Enter at least three modules. Use one line per module in this format:")
            Surface(color=MaterialTheme.colorScheme.surfaceVariant, shape=MaterialTheme.shapes.medium) {
                Text("CODE | Module title\nECS1501 | Economics IA\nMNB1501 | Business Management IA\nFAC1502 | Financial Accounting", modifier=Modifier.padding(12.dp), style=MaterialTheme.typography.bodySmall)
            }
            OutlinedTextField(
                value=bulkModuleLines,
                onValueChange={ bulkModuleLines=it },
                label={ Text("Module code | Module title") },
                placeholder={ Text("CODE | Module title") },
                modifier=Modifier.fillMaxWidth(),
                minLines=6,
                maxLines=12,
                enabled=!busy
            )
            val parsedRows = bulkModuleLines.lines().mapNotNull { line ->
                val parts = line.split("|", limit=2)
                if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) parts[0].trim() to parts[1].trim() else null
            }
            Text("${parsedRows.size} valid module rows detected · At least 3 required", style=MaterialTheme.typography.bodySmall)
            Button(
                enabled=!busy && parsedRows.size >= 3 && q != null,
                onClick={
                    job {
                        backend.bulkCreateModules(q!!.id, parsedRows)
                        ms = backend.modules(q!!.id)
                        section = "modules"
                        notice = "Successfully added ${parsedRows.size} module records as drafts. You can review and publish them individually."
                    }
                },
                modifier=Modifier.fillMaxWidth()
            ) { Text("Upload ${parsedRows.size} modules") }
            OutlinedButton(enabled=!busy, onClick={ section="modules" }) { Text("Cancel") }
        }
        "documents" -> {
            Text("Documents · ${m?.title}", style=MaterialTheme.typography.titleLarge)
            Text("Create a document record first, then connect its PDF from your private Google Drive folder.")
            Button(enabled=!busy, onClick={ edit("documents", null, "", "", "", false, m!!.id) }) { Text("Add document") }
            if (!busy && ds.isEmpty()) Text("No documents yet.")
            ds.forEach { item -> Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) {
                Text(item.title, style=MaterialTheme.typography.titleMedium); Text(item.category); Text(if(item.published) "Published" else "Draft")
                Row {
                    TextButton(enabled=!busy, onClick={ edit("documents", item.id, item.title, item.description, "", item.published, m!!.id, item.category, year=item.academicYear?.toString().orEmpty(), sem=item.semester) }) { Text("Edit") }
                    TextButton(enabled=!busy, onClick={
                        linkingDocument = item
                        section = "drive"
                        job { driveFiles = backend.drivePdfs() }
                    }) { Text("Choose Drive PDF") }
                    TextButton(enabled=!busy, onClick={ pendingDelete="documents" to item.id }) { Text("Delete") }
                }
            } } }
            OutlinedButton(onClick={ loadModules(q!!) }) { Text("Back") }
        }
        "drive" -> {
            Text("Google Drive PDFs", style=MaterialTheme.typography.titleLarge)
            Text("Choose the PDF to connect to: ${linkingDocument?.title.orEmpty()}")
            Text("Only PDF files in the configured private study folder are shown.")
            OutlinedButton(enabled=!busy, onClick={ job { driveFiles = backend.drivePdfs() } }) { Text("Refresh list") }
            if (!busy && driveFiles.isEmpty()) Text("No PDFs found in the connected Drive folder.")
            driveFiles.forEach { file ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(file.name, style=MaterialTheme.typography.titleMedium)
                        if (file.sizeBytes.isNotBlank()) Text("Size: ${file.sizeBytes} bytes", style=MaterialTheme.typography.bodySmall)
                        Button(enabled=!busy && linkingDocument != null, onClick={
                            val target = linkingDocument
                            if (target != null) job {
                                backend.linkDrivePdf(target.id, file.id)
                                ds = backend.documents(m!!.id)
                                linkingDocument = null
                                section = "documents"
                                notice = "PDF linked to ${target.title}."
                            }
                        }) { Text("Link this PDF") }
                    }
                }
            }
            OutlinedButton(enabled=!busy, onClick={ linkingDocument=null; section="documents" }) { Text("Cancel") }
        }
        "edit" -> {
            Text(if(itemId==null) "Create ${table.dropLast(1)}" else "Edit ${table.dropLast(1)}", style=MaterialTheme.typography.titleLarge)
            OutlinedTextField(value=title, onValueChange={ title=it }, label={ Text("Title") }, modifier=Modifier.fillMaxWidth())
            if (table=="modules" || table=="qualifications") OutlinedTextField(value=code, onValueChange={ code=it }, label={ Text(if (table=="modules") "Module code" else "Qualification code") }, modifier=Modifier.fillMaxWidth())
            if (table=="modules") { OutlinedTextField(value=credits, onValueChange={ credits=it }, label={ Text("Credits") }, modifier=Modifier.fillMaxWidth()); OutlinedTextField(value=nqfLevel, onValueChange={ nqfLevel=it }, label={ Text("NQF level") }, modifier=Modifier.fillMaxWidth()); OutlinedTextField(value=semester, onValueChange={ semester=it }, label={ Text("Semester (e.g. 1, 2 or year)") }, modifier=Modifier.fillMaxWidth()); OutlinedTextField(value=academicYear, onValueChange={ academicYear=it }, label={ Text("Academic year") }, modifier=Modifier.fillMaxWidth()); OutlinedTextField(value=officialUrl, onValueChange={ officialUrl=it }, label={ Text("Official UNISA URL") }, modifier=Modifier.fillMaxWidth()) }
            if (table=="qualifications") { OutlinedTextField(value=academicYear, onValueChange={ academicYear=it }, label={ Text("Academic year") }, modifier=Modifier.fillMaxWidth()); OutlinedTextField(value=officialUrl, onValueChange={ officialUrl=it }, label={ Text("Official UNISA URL") }, modifier=Modifier.fillMaxWidth()) }
            if (table=="documents") { OutlinedTextField(value=academicYear, onValueChange={ academicYear=it }, label={ Text("Academic year") }, modifier=Modifier.fillMaxWidth()); OutlinedTextField(value=semester, onValueChange={ semester=it }, label={ Text("Semester (optional)") }, modifier=Modifier.fillMaxWidth()) }
            if (table=="qualifications") OutlinedTextField(value=level, onValueChange={ level=it }, label={ Text("Qualification level (e.g. Bachelor's, Honours, Postgraduate Diploma)") }, modifier=Modifier.fillMaxWidth())
            OutlinedTextField(value=description, onValueChange={ description=it }, label={ Text("Description") }, modifier=Modifier.fillMaxWidth())
            if (table=="qualifications") {
                Text("Assign college:")
                colleges.forEach { choice -> Row { RadioButton(selected=parentId==choice.id, onClick={parentId=choice.id}); Text(choice.name, modifier=Modifier.padding(top=14.dp)) } }
            }
            if (table=="modules") {
                Text("Assign qualification:")
                qs.forEach { choice -> Row { RadioButton(selected=parentId==choice.id, onClick={parentId=choice.id}); Text(choice.title, modifier=Modifier.padding(top=14.dp)) } }
            }
            if (table=="documents") {
                Text("Material category")
                MaterialCategories.forEach { choice -> Row { RadioButton(selected=category==choice, onClick={category=choice}); Text(choice, modifier=Modifier.padding(top=14.dp)) } }
                Text("Assign module in ${q?.title}:")
                ms.forEach { choice -> Row { RadioButton(selected=parentId==choice.id, onClick={parentId=choice.id}); Text(choice.title, modifier=Modifier.padding(top=14.dp)) } }
            }
            Row { Checkbox(checked=published, onCheckedChange={ published=it }); Text("Published", modifier=Modifier.padding(top=14.dp)) }
            Button(enabled=!busy, onClick={
                if(title.isBlank() || parentId.isBlank()) notice="Enter a title and select the parent record."
                else job {
                    backend.saveItem(table, itemId, title, description, code, parentId.takeIf { it.isNotBlank() }, published, category, level, academicYear.toIntOrNull(), credits.toIntOrNull(), nqfLevel.toIntOrNull(), semester, officialUrl)
                    when(table) { "qualifications" -> { qs=backend.qualifications(); section="qualifications" }; "modules" -> { ms=backend.modules(q!!.id); section="modules" }; else -> { ds=backend.documents(m!!.id); section="documents" } }
                    notice="Saved."
                }
            }) { Text("Save") }
            OutlinedButton(enabled=!busy, onClick={ section=when(table) { "qualifications" -> "qualifications"; "modules" -> "modules"; else -> "documents" } }) { Text("Cancel") }
        }
    }
    if (showCancelWorkflowDialog) {
        AlertDialog(
            onDismissRequest = { showCancelWorkflowDialog = false },
            title = { Text("Cancel the active Telegram process?") },
            text = {
                Text("The collector will finish its current safe processing batch, save its progress and stop before starting another group. Any completed downloads remain saved.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCancelWorkflowDialog = false
                        job {
                            backend.requestTelegramWorkflowStop()
                            telegramControl = backend.telegramCollectionControl()
                            notice = "Cancellation requested. The current safe batch will finish before the workflow stops."
                        }
                    },
                    enabled = !busy
                ) { Text("Cancel process", color = Danger) }
            },
            dismissButton = {
                TextButton(onClick = { showCancelWorkflowDialog = false }) { Text("Keep running") }
            }
        )
    }
    pendingDelete?.let { (t,id) ->
        AlertDialog(onDismissRequest={ pendingDelete=null }, title={ Text("Delete this record?") }, text={ Text("This cannot be undone. Records with dependent modules or documents cannot be deleted.") }, confirmButton={ TextButton(enabled=!busy, onClick={ pendingDelete=null; job { backend.deleteItem(t,id); when(t) { "qualifications" -> qs=backend.qualifications(); "modules" -> ms=backend.modules(q!!.id); else -> ds=backend.documents(m!!.id) }; notice="Deleted." } }) { Text("Delete") } }, dismissButton={ TextButton(onClick={ pendingDelete=null }) { Text("Cancel") } })
    }
}

@Composable
private fun AdminMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = Navy)
            Text(label, style = MaterialTheme.typography.labelSmall, color = Muted)
        }
    }
}
