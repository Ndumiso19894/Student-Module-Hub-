package org.studentmodulehub.app

import android.app.Activity
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.io.File
import kotlinx.coroutines.launch

private data class PendingStudyDownload(
    val id: String,
    val title: String,
    val folderId: String? = null,
    val isMegaFile: Boolean,
    val expectedSize: Long = 0L,
    val saveToDevice: Boolean = false
)

private fun studyDocumentMimeType(file: File): String {
    val extension = file.extension.lowercase(java.util.Locale.ROOT)
    return android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: when (extension) {
        "doc" -> "application/msword"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "xls" -> "application/vnd.ms-excel"
        "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        "ppt" -> "application/vnd.ms-powerpoint"
        "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        "pdf" -> "application/pdf"
        "txt" -> "text/plain"
        "csv" -> "text/csv"
        "rtf" -> "application/rtf"
        "odt" -> "application/vnd.oasis.opendocument.text"
        "ods" -> "application/vnd.oasis.opendocument.spreadsheet"
        "odp" -> "application/vnd.oasis.opendocument.presentation"
        else -> "*/*"
    }
}

class MainActivity : ComponentActivity() {
    private var callback by mutableStateOf<Pair<String, String>?>(null)
    private var updateCheckRequest by mutableIntStateOf(0)
    private fun receive(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme == "org.studentmodulehub.app" && uri.host == "auth" &&
            uri.path in listOf("/confirm", "/recovery", "/google")
        ) {
            uri.getQueryParameter("code")?.let { callback = uri.path.orEmpty() to it }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(11, 18, 32)
        window.navigationBarColor = android.graphics.Color.rgb(21, 30, 50)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        receive(intent)
        val updateConstraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val updateWork = PeriodicWorkRequestBuilder<StudymateUpdateWorker>(24, java.util.concurrent.TimeUnit.HOURS)
            .setConstraints(updateConstraints)
            .build()
        WorkManager.getInstance(applicationContext).enqueueUniquePeriodicWork(
            "studymate-background-update-check",
            ExistingPeriodicWorkPolicy.KEEP,
            updateWork
        )
        val backend = Backend(applicationContext)
        setContent { StudymateTheme { HubApp(backend, callback, updateCheckRequest) { callback = null } } }
    }

    override fun onResume() {
        super.onResume()
        updateCheckRequest++
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        receive(intent)
    }
}

/**
 * Root of the 2.0 application. Owns the navigation stack, session state,
 * shared data caches and the scaffold (header, bottom navigation, snackbar).
 */
@Composable
fun HubApp(backend: Backend, callback: Pair<String, String>?, updateCheckRequest: Int, clearCallback: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember {
        context.getSharedPreferences("student_hub_preferences", android.content.Context.MODE_PRIVATE)
    }
    val stateHolder = rememberSaveableStateHolder()
    var message by remember { mutableStateOf("") }
    // CI-only walkthrough entry: launches the existing sample-data experience without authentication.
    val demoLaunch = BuildConfig.DEBUG && (context as? Activity)?.intent?.getBooleanExtra("smh_demo_mode", false) == true

    // --- Navigation ---------------------------------------------------------
    val stack = remember {
        NavStack(
            Screen(
                if (demoLaunch) Routes.HOME
                else if (prefs.getBoolean("onboarding_complete", false)) Routes.WELCOME
                else Routes.ONBOARDING
            )
        )
    }
    var navVersion by remember { mutableIntStateOf(0) }
    fun push(screen: Screen) {
        message = ""
        if (stack.push(screen)) navVersion++
    }
    fun pop() {
        message = ""
        if (stack.pop() != null) navVersion++
    }
    fun switchTab(tab: HubTab) {
        message = ""
        stack.switchTab(Screen(tab.route, label = tab.label))
        navVersion++
    }
    fun resetTo(screen: Screen) {
        message = ""
        stack.reset(screen)
        navVersion++
    }
    // Observe the version state so mutations to the plain Kotlin NavStack trigger Compose recomposition.
    val current = remember(navVersion) { stack.current }

    // --- Session and shared state -------------------------------------------
    var profile by remember { mutableStateOf<Profile?>(null) }
    var avatarUri by remember { mutableStateOf("") }
    LaunchedEffect(profile?.id) {
        avatarUri = profile?.id?.let { prefs.getString("avatar_uri_$it", "").orEmpty() }.orEmpty()
    }
    var demo by remember { mutableStateOf(demoLaunch) }
    var busy by remember { mutableStateOf(false) }
    var refreshingData by remember { mutableStateOf(false) }

    val cachedCatalogue = remember { loadCachedCatalogue(prefs) }
    var colleges by remember { mutableStateOf(cachedCatalogue?.colleges ?: emptyList()) }
    var qualifications by remember { mutableStateOf(cachedCatalogue?.qualifications ?: emptyList()) }
    var allModules by remember { mutableStateOf(cachedCatalogue?.modules ?: emptyList()) }
    var catalogueLoaded by remember { mutableStateOf(cachedCatalogue != null) }

    var driveModules by remember { mutableStateOf(loadCachedDriveModules(prefs)) }
    var driveModulesLoaded by remember { mutableStateOf(driveModules.isNotEmpty()) }
    var favoriteDriveIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var lastStudyTitle by remember { mutableStateOf(prefs.getString("last_study_title", "").orEmpty()) }
    var lastStudySubtitle by remember { mutableStateOf(prefs.getString("last_study_subtitle", "").orEmpty()) }

    val folderContents = remember { mutableStateMapOf<String, DriveFolderContents>() }
    val folderErrors = remember { mutableStateMapOf<String, String>() }
    val loadingFolders = remember { mutableStateMapOf<String, Boolean>() }

    val documentsByModule = remember { mutableStateMapOf<String, List<Document>>() }
    val loadingDocuments = remember { mutableStateMapOf<String, Boolean>() }

    var localDownloads by remember { mutableStateOf<List<File>>(emptyList()) }
    val downloadProgress = remember { mutableStateMapOf<String, Pair<Long, Long>>() }
    val activeDownloadIds = remember { mutableStateListOf<String>() }
    val pausedDownloadIds = remember { mutableStateListOf<String>() }
    var pendingStudyDownload by remember { mutableStateOf<PendingStudyDownload?>(null) }
    var pendingSaveSource by remember { mutableStateOf<File?>(null) }
    var selectedSaveUri by remember { mutableStateOf<Uri?>(null) }
    val saveFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (uri == null) {
            pendingSaveSource = null
            message = "Save cancelled."
        } else {
            selectedSaveUri = uri
        }
    }
    var availableUpdate by remember { mutableStateOf<StudymateUpdate?>(null) }
    var dismissedUpdateVersion by remember { mutableStateOf(prefs.getString("dismissed_update_version", "").orEmpty()) }
    var updateBusy by remember { mutableStateOf(false) }
    var updateMessage by remember { mutableStateOf("") }
    var downloadedUpdateApk by remember(availableUpdate?.versionName) {
        mutableStateOf(availableUpdate?.let { StudymateUpdater.validCachedApk(context, it) })
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) availableUpdate?.let { StudymateUpdater.notifyIfNeeded(context, it) }
    }

    var featuredYoutubeUrl by remember { mutableStateOf("") }
    var exitArmedAt by remember { mutableStateOf(0L) }
    val snackbarHostState = remember { SnackbarHostState() }
    val online = isOnline(context)

    // --- Helpers -------------------------------------------------------------
    fun errorMessage(e: Exception): String {
        return when (e) {
            is BackendException -> when (e.code) {
                400, 401 -> "We couldn't sign you in. Check your email and password, then try again."
                403 -> "You don't have permission to complete this action. Contact support if you think this is a mistake."
                404 -> "The requested information could not be found. Refresh the screen and try again."
                429 -> "Too many attempts. Please wait a little before trying again."
                in 500..599 -> "The service is temporarily unavailable. Please try again shortly."
                else -> "We couldn't complete that request. Please try again."
            }
            is java.net.UnknownHostException, is java.net.ConnectException ->
                "You're offline or the connection is unavailable. Check your internet and try again."
            is java.net.SocketTimeoutException ->
                "The connection took too long. Please try again."
            is java.io.IOException ->
                "We couldn't complete this action. Check your connection and try again."
            else -> "Something went wrong. Please try again. If the problem continues, contact support."
        }
    }

    fun run(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        message = ""
        scope.launch {
            try {
                action()
            } catch (e: Exception) {
                message = errorMessage(e)
            } finally {
                busy = false
            }
        }
    }

    fun refreshData(showResult: Boolean) {
        if (demo || !backend.configured || profile == null || refreshingData) {
            if (showResult && (demo || profile == null)) scope.launch { snackbarHostState.showSnackbar("Sign in to refresh your study data.") }
            return
        }
        refreshingData = true
        scope.launch {
            try {
                val freshColleges = backend.colleges()
                val freshQualifications = backend.qualifications()
                val freshModules = backend.allModules()
                val freshFolders = backend.driveModuleFolders()
                colleges = freshColleges
                qualifications = freshQualifications
                allModules = freshModules
                catalogueLoaded = true
                saveCachedCatalogue(prefs, freshColleges, freshQualifications, freshModules)
                driveModules = freshFolders
                driveModulesLoaded = true
                saveCachedDriveModules(prefs, freshFolders)
                if (current.route == Routes.FOLDER) {
                    val folderId = current.arg.orEmpty()
                    val freshContents = backend.driveFolderContents(folderId)
                    folderContents[folderId] = freshContents
                    folderErrors.remove(folderId)
                    saveCachedFolderContents(prefs, folderId, freshContents)
                } else if (current.route == Routes.MODULE_RECORD) {
                    val module = freshModules.firstOrNull { it.id == current.arg }
                    if (module != null) { val freshDocuments = backend.documents(module.id); documentsByModule[module.id] = freshDocuments; saveCachedDocuments(prefs, module.id, freshDocuments) }
                }
                if (showResult) snackbarHostState.showSnackbar("Study data refreshed.")
            } catch (error: Exception) {
                if (showResult) snackbarHostState.showSnackbar(errorMessage(error))
                android.util.Log.w("Studymate", "Data refresh failed; keeping the last available data.", error)
            } finally {
                refreshingData = false
            }
        }
    }

    // --- Data loading --------------------------------------------------------
    fun ensureCatalogue(force: Boolean = false) {
        if (demo) return
        if (!backend.configured) return
        val cacheAge = System.currentTimeMillis() - prefs.getLong("catalogue_cache_time", 0L)
        if (catalogueLoaded && !force && cacheAge < 6L * 60L * 60L * 1000L) return
        run {
            val freshColleges = backend.colleges()
            val freshQualifications = backend.qualifications()
            val freshModules = backend.allModules()
            colleges = freshColleges
            qualifications = freshQualifications
            allModules = freshModules
            catalogueLoaded = true
            saveCachedCatalogue(prefs, freshColleges, freshQualifications, freshModules)
        }
    }

    fun ensureDriveModules(force: Boolean = false) {
        if (demo) return
        if (!backend.configured) return
        val cacheAge = System.currentTimeMillis() - prefs.getLong("mega_modules_cache_time", 0L)
        if (driveModulesLoaded && !force && cacheAge < 2L * 60L * 1000L) return
        run {
            driveModules = backend.driveModuleFolders()
            saveCachedDriveModules(prefs, driveModules)
            driveModulesLoaded = true
        }
    }

    fun ensureFolderContents(folder: DriveModuleFolder) {
        if (demo) {
            folderContents[folder.id] = DriveFolderContents(
                emptyList(),
                listOf(
                    DriveFolderPdf("sample-file-1", "${folder.name} Study Guide.pdf", "524288", "2026-01-10T10:00:00Z"),
                    DriveFolderPdf("sample-file-2", "${folder.name} Assignment 01.pdf", "131072", "2026-01-12T10:00:00Z")
                )
            )
            return
        }
        val cachedAt = prefs.getLong("folder_cache_time_" + folder.id, 0L)
        val cacheIsFresh = cachedAt > 0L && System.currentTimeMillis() - cachedAt < 12L * 60L * 60L * 1000L
        if (folderContents.containsKey(folder.id) && cacheIsFresh) return
        if (!folderContents.containsKey(folder.id)) {
            loadCachedFolderContents(prefs, folder.id)?.let { folderContents[folder.id] = it }
        }
        if (folderContents.containsKey(folder.id) && cacheIsFresh) return
        if (loadingFolders[folder.id] == true) return
        loadingFolders[folder.id] = true
        folderErrors.remove(folder.id)
        scope.launch {
            try {
                val fresh = backend.driveFolderContents(folder.id)
                folderContents[folder.id] = fresh
                saveCachedFolderContents(prefs, folder.id, fresh)
            } catch (e: Exception) {
                if (!folderContents.containsKey(folder.id)) folderErrors[folder.id] = errorMessage(e)
            } finally {
                loadingFolders.remove(folder.id)
            }
        }
    }

    fun ensureDocuments(module: Module) {
        if (demo) {
            documentsByModule[module.id] = listOf(
                Document("sample-doc-1", "${module.code} Study Guide", "Sample study guide for navigation testing.", true, "Study Guides")
            )
            return
        }
        val cachedAt = prefs.getLong("documents_cache_time_" + module.id, 0L)
        val cacheIsFresh = cachedAt > 0L && System.currentTimeMillis() - cachedAt < 12L * 60L * 60L * 1000L
        if (documentsByModule.containsKey(module.id) && cacheIsFresh) return
        if (!documentsByModule.containsKey(module.id)) {
            loadCachedDocuments(prefs, module.id)?.let { documentsByModule[module.id] = it }
        }
        if (documentsByModule.containsKey(module.id) && cacheIsFresh) return
        if (loadingDocuments[module.id] == true) return
        loadingDocuments[module.id] = true
        scope.launch {
            try {
                val fresh = backend.documents(module.id)
                documentsByModule[module.id] = fresh
                saveCachedDocuments(prefs, module.id, fresh)
            } catch (e: Exception) {
                if (!documentsByModule.containsKey(module.id)) message = errorMessage(e)
            } finally {
                loadingDocuments.remove(module.id)
            }
        }
    }

    fun refreshDownloads() {
        val folder = File(context.filesDir, "studymate-downloads")
        localDownloads = folder.listFiles()
            ?.filter { it.isFile && !it.name.endsWith(".part", true) && !it.name.endsWith(".block", true) }
            ?.sortedByDescending { it.lastModified() }
            ?.take(100) ?: emptyList()
    }

    fun clearDownloads() {
        val folder = File(context.filesDir, "studymate-downloads")
        folder.listFiles()?.forEach { it.delete() }
        refreshDownloads()
        message = "Removed Scholentra local download copies. Files saved to folders you selected were not deleted."
    }

    // --- Navigation flows ----------------------------------------------------
    fun completeOnboarding() {
        prefs.edit().putBoolean("onboarding_complete", true).apply()
        if (stack.current.route == Routes.ONBOARDING) resetTo(Screen(Routes.WELCOME))
    }

    fun replayOnboarding() {
        prefs.edit().putBoolean("onboarding_complete", false).apply()
        resetTo(Screen(Routes.ONBOARDING))
    }

    fun openSearch() {
        ensureCatalogue()
        ensureDriveModules()
        push(Screen(Routes.SEARCH, label = "Search"))
    }

    fun openModulesTab() {
        switchTab(HubTab.Modules)
        if (demo) driveModules = sampleDriveModules()
        else ensureDriveModules()
    }

    fun openFolder(folder: DriveModuleFolder) {
        push(Screen(Routes.FOLDER, folder.id, folder.name, trail = listOf(folder)))
        ensureFolderContents(folder)
    }

    fun openSubfolder(parent: Screen, sub: DriveModuleFolder) {
        val trail = parent.trail + sub
        push(Screen(Routes.FOLDER, sub.id, sub.name, trail = trail))
        ensureFolderContents(sub)
    }

    fun openViewer(pdf: DriveFolderPdf, entry: Screen) {
        if (!backend.configured || demo) {
            message = "Sign in to download study materials."
            return
        }
        pendingStudyDownload = PendingStudyDownload(
            id = pdf.id,
            title = pdf.name,
            folderId = entry.trail.lastOrNull()?.id,
            isMegaFile = true,
            expectedSize = pdf.sizeBytes.toLongOrNull() ?: 0L
        )
    }

    // --- Downloads -----------------------------------------------------------
    fun openDownloadedPdf(file: File) {
        if (!file.isFile || file.length() <= 0L) {
            message = "This downloaded file is missing or incomplete. Download it again before opening."
            return
        }
        try {
            val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
            val mime = studyDocumentMimeType(file)
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(viewIntent, "Open with"))
        } catch (error: android.content.ActivityNotFoundException) {
            message = "No installed app can open this file type. Install a compatible app and try again."
        } catch (error: Exception) {
            message = error.message?.takeIf { it.isNotBlank() } ?: "Scholentra could not open this downloaded file."
        }
    }

    fun continueStudy() {
        when (prefs.getString("last_study_kind", "").orEmpty()) {
            "local" -> {
                val path = prefs.getString("last_study_file_path", "").orEmpty()
                val file = path.takeIf { it.isNotBlank() }?.let(::File)
                if (file?.isFile == true) openDownloadedPdf(file)
                else message = "That downloaded PDF is no longer available on this device. Choose a module to continue."
            }
            "drive" -> {
                val rawTrail = prefs.getString("last_study_trail", "[]").orEmpty()
                val trail = mutableListOf<DriveModuleFolder>()
                try {
                    val array = org.json.JSONArray(rawTrail)
                    for (i in 0 until array.length()) {
                        val item = array.getJSONObject(i)
                        trail.add(DriveModuleFolder(item.getString("id"), item.getString("name"), item.optString("modifiedAt")))
                    }
                } catch (_: Exception) { trail.clear() }
                val id = prefs.getString("last_study_id", "").orEmpty()
                val name = prefs.getString("last_study_name", "").orEmpty()
                if (id.isBlank() || name.isBlank() || trail.isEmpty()) {
                    message = "The last study document could not be restored. Browse your modules to continue."
                } else {
                    val pdf = DriveFolderPdf(id, name, prefs.getString("last_study_size", "").orEmpty(), prefs.getString("last_study_modified", "").orEmpty())
                    val parent = Screen(Routes.FOLDER, trail.last().id, trail.last().name, trail = trail)
                    openViewer(pdf, parent)
                }
            }
            else -> openModulesTab()
        }
    }

    fun openColleges() {
        push(Screen(Routes.COLLEGES, label = "Colleges"))
        if (demo) colleges = listOf(College("SAMPLE", "Sample College"))
        else ensureCatalogue()
    }

    fun openCollege(college: College) {
        push(Screen(Routes.QUALIFICATIONS, college.id, college.name))
    }

    fun openQualification(q: Qualification) {
        push(Screen(Routes.MODULE_LIST, q.id, q.title))
    }

    fun openModuleRecord(m: Module) {
        push(Screen(Routes.MODULE_RECORD, m.id, m.code.ifBlank { m.title }))
        ensureDocuments(m)
    }

    fun openServices() {
        push(Screen(Routes.SERVICES, label = "Student services"))
    }

    fun openDownloadsTab() {
        switchTab(HubTab.Downloads)
        refreshDownloads()
    }

    fun openFavorites() {
        if (demo) driveModules = sampleDriveModules()
        else ensureDriveModules()
        push(Screen(Routes.FAVORITES, label = "Favourites"))
    }

    fun openRequest() {
        push(Screen(Routes.REQUEST, label = "Request a module"))
    }

    fun openContact() {
        push(Screen(Routes.CONTACT, label = "Contact & support"))
    }

    fun openStudentGuide() {
        push(Screen(Routes.STUDENT_GUIDE, label = "UNISA Student Guide"))
    }

    fun openStudyPlanner() {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://scholentra.co.za/study-planner.html")))
        } catch (_: Exception) {
            message = "No app is available to open the study planner."
        }
    }

    fun openReviews() {
        push(Screen(Routes.REVIEWS, label = "Student reviews"))
    }

    fun openYoutube() {
        push(Screen(Routes.YOUTUBE, label = "Student videos"))
        if (!demo && backend.configured && featuredYoutubeUrl.isBlank()) {
            scope.launch {
                try {
                    featuredYoutubeUrl = backend.youtubeFeaturedVideo()
                } catch (_: Exception) {
                    featuredYoutubeUrl = ""
                }
            }
        }
    }

    fun openProfile() {
        switchTab(HubTab.Profile)
    }

    fun openSettings() {
        push(Screen(Routes.SETTINGS, label = "Settings"))
    }

    fun openPrivacyPolicy() {
        push(Screen(Routes.PRIVACY, label = "Privacy Policy"))
    }

    fun openTermsOfService() {
        push(Screen(Routes.TERMS, label = "Terms of Service"))
    }

    fun openAdmin() {
        push(Screen(Routes.ADMIN, label = "Administrator"))
    }

    fun openExternalLink(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)))
        } catch (_: Exception) {
            message = "No app is available to open this link."
        }
    }

    fun requestPdfSave(pending: PendingStudyDownload) {
        if (!backend.configured || demo) {
            message = "Sign in to download study materials."
            return
        }
        if (pending.id in activeDownloadIds) return
        if (activeDownloadIds.size >= 2) {
            message = "Two downloads are already running. Wait for one to finish before starting another."
            return
        }
        pendingStudyDownload = pending
    }

    fun saveDownloadedPdfToDevice(file: File) {
        if (!file.isFile || file.length() <= 0L) {
            message = "The downloaded file is not available to save. Please download it again."
            return
        }
        pendingSaveSource = file
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = studyDocumentMimeType(file)
            putExtra(Intent.EXTRA_TITLE, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        try {
            saveFileLauncher.launch(intent)
        } catch (error: Exception) {
            pendingSaveSource = null
            message = error.message?.takeIf { it.isNotBlank() } ?: "Android could not open the device save location."
        }
    }

    fun saveMegaFileToDevice(pdf: DriveFolderPdf, folderId: String) {
        requestPdfSave(PendingStudyDownload(
            pdf.id, pdf.name, folderId, true,
            pdf.sizeBytes.toLongOrNull() ?: 0L,
            saveToDevice = true
        ))
    }

    fun downloadAndOpenMegaPdf(pdf: DriveFolderPdf, folderId: String) {
        requestPdfSave(PendingStudyDownload(pdf.id, pdf.name, folderId, true, pdf.sizeBytes.toLongOrNull() ?: 0L))
    }

    fun downloadAndOpenDocument(doc: Document) {
        requestPdfSave(PendingStudyDownload(doc.id, doc.title, null, false))
    }

    LaunchedEffect(pendingStudyDownload) {
        val pending = pendingStudyDownload ?: return@LaunchedEffect
        if (pending.id in activeDownloadIds) return@LaunchedEffect
        if (activeDownloadIds.size >= 2) {
            message = "Two downloads are already running. Wait for one to finish before starting another."
            return@LaunchedEffect
        }
        activeDownloadIds.add(pending.id)
        downloadProgress[pending.id] = 0L to -1L
        val folder = File(context.filesDir, "studymate-downloads").apply { mkdirs() }
        val safeName = pending.title.trim().replace(Regex("""[\\/:*?"<>|]"""), "_")
            .take(180).ifBlank { "study-material" }
        val staging = File(folder, "." + pending.id.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".part")
        var saved = File(folder, safeName)
        try {
            if (pending.isMegaFile) {
                backend.downloadDrivePdf(
                    pending.id,
                    pending.folderId ?: error("Module folder is missing."),
                    staging,
                    expectedSize = pending.expectedSize,
                    shouldPause = { pending.id in pausedDownloadIds }
                ) { received, total ->
                    downloadProgress[pending.id] = received to total
                }
            } else {
                val originalName = backend.downloadMaterial(
                    pending.id,
                    staging,
                    shouldPause = { pending.id in pausedDownloadIds }
                ) { received, total ->
                    downloadProgress[pending.id] = received to total
                }
                if (originalName.isNotBlank()) {
                    val preservedName = originalName.trim().replace(Regex("""[\\/:*?"<>|]"""), "_").take(180)
                    if (preservedName.isNotBlank()) saved = File(folder, preservedName)
                }
            }
            check(staging.isFile && staging.length() > 0L) { "The downloaded file is empty." }
            if (saved.exists() && !saved.delete()) throw java.io.IOException("An older file with this name could not be replaced.")
            if (!staging.renameTo(saved)) { staging.copyTo(saved, overwrite = true); staging.delete() }
            downloadProgress[pending.id] = saved.length() to saved.length()
            prefs.edit().putString("last_study_kind", "local")
                .putString("last_study_file_path", saved.absolutePath)
                .putString("last_study_title", saved.name.substringBeforeLast('.', saved.name))
                .putString("last_study_subtitle", "Downloaded file • available offline").apply()
            lastStudyTitle = saved.name.substringBeforeLast('.', saved.name)
            lastStudySubtitle = "Downloaded file • available offline"
            refreshDownloads()
            if (pending.saveToDevice) {
                message = "Download complete. Choose where to save " + saved.name + " on your device."
                saveDownloadedPdfToDevice(saved)
            } else {
                message = "Download complete. Choose an app to open " + saved.name + "."
                openDownloadedPdf(saved)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            staging.delete(); downloadProgress.remove(pending.id); throw e
        } catch (e: Exception) {
            staging.delete(); downloadProgress.remove(pending.id)
            saved.takeIf { it.exists() && it.length() == 0L }?.delete()
            message = e.message?.takeIf { it.isNotBlank() } ?: errorMessage(e)
        } finally {
            activeDownloadIds.remove(pending.id)
            pausedDownloadIds.remove(pending.id)
            if (pendingStudyDownload?.id == pending.id) pendingStudyDownload = null
        }
    }

    LaunchedEffect(selectedSaveUri) {
        val destinationUri = selectedSaveUri ?: return@LaunchedEffect
        val sourceFile = pendingSaveSource
        selectedSaveUri = null
        pendingSaveSource = null
        if (sourceFile == null) return@LaunchedEffect
        try {
            check(sourceFile.isFile && sourceFile.length() > 0L) {
                "The downloaded file is no longer available."
            }
            val copiedBytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val output = context.contentResolver.openOutputStream(destinationUri, "w")
                    ?: throw java.io.IOException("Android could not open the selected save location.")
                output.use { stream ->
                    sourceFile.inputStream().buffered().use { input -> input.copyTo(stream) }
                }
            }
            check(copiedBytes == sourceFile.length()) {
                "Android saved only $copiedBytes of ${sourceFile.length()} bytes."
            }
            message = "Saved " + sourceFile.name + " to your device."
        } catch (error: kotlinx.coroutines.CancellationException) {
            try { context.contentResolver.delete(destinationUri, null, null) } catch (_: Exception) {}
            throw error
        } catch (error: Exception) {
            try { context.contentResolver.delete(destinationUri, null, null) } catch (_: Exception) {}
            message = error.message?.takeIf { it.isNotBlank() } ?: "The file could not be saved to your device."
        }
    }

    // --- Favourites ----------------------------------------------------------
    fun toggleFavorite(folder: DriveModuleFolder) {
        val next = if (folder.id in favoriteDriveIds) favoriteDriveIds - folder.id else favoriteDriveIds + folder.id
        favoriteDriveIds = next
        prefs.edit().putStringSet("favorite_mega_ids", next).apply()
    }

    // --- Authentication ------------------------------------------------------
    fun signInWithGoogle() {
        if (!backend.configured) {
            message = "Google sign-in is not configured in this build."
            return
        }
        val activity = context as? Activity
        if (activity == null) {
            message = "Google sign-in could not start from this screen. Please try again."
            return
        }
        if (busy) return
        busy = true
        message = ""
        scope.launch {
            try {
                profile = backend.signInWithGoogle(activity)
                demo = false
                resetTo(Screen(Routes.HOME, label = "Home"))
                message = "Google sign-in successful."
            } catch (e: Exception) {
                message = errorMessage(e)
            } finally {
                busy = false
            }
        }
    }

    fun signOut() {
        val wasDemo = demo
        run {
            if (!wasDemo) backend.logout()
            profile = null
            demo = false
            folderContents.clear()
            folderErrors.clear()
            documentsByModule.clear()
            catalogueLoaded = false
            colleges = emptyList()
            qualifications = emptyList()
            allModules = emptyList()
            driveModules = emptyList()
            driveModulesLoaded = false
            featuredYoutubeUrl = ""
            resetTo(Screen(Routes.WELCOME))
        }
    }

    fun sendModuleRequest(code: String, name: String, qualification: String, notes: String) {
        val currentProfile = profile
        if (currentProfile == null) {
            message = "Please sign in before requesting a module."
            return
        }
        run {
            backend.submitModuleRequest(currentProfile.id, code, name, qualification, notes)
            message = "Your module request has been saved. Your email app will open so you can send the notification."
            val subject = "Scholentra - Module request: ${code.trim()}"
            val body = "Module code: ${code.trim()}\nModule name: ${name.trim()}\nQualification: ${qualification.trim()}\nAdditional details: ${notes.trim()}\nStudent email: ${currentProfile.email}"
            val mailUri = android.net.Uri.parse("mailto:msanindumiso@gmail.com?subject=${android.net.Uri.encode(subject)}&body=${android.net.Uri.encode(body)}")
            try {
                context.startActivity(Intent(Intent.ACTION_SENDTO, mailUri))
            } catch (_: Exception) {
                message = "Your request has been saved, but no email app was found. You can contact the administrator using Contact & Support."
            }
            resetTo(Screen(Routes.HOME, label = "Home"))
        }
    }

    LaunchedEffect(updateCheckRequest, profile?.id, demo) {
        if (updateCheckRequest > 0 && profile != null && !demo) refreshData(showResult = false)
    }

    LaunchedEffect(updateCheckRequest) {
        try {
            val update = StudymateUpdater.checkLatest()
            if (update != null) {
                if (update.versionName != dismissedUpdateVersion) availableUpdate = update
                if (Build.VERSION.SDK_INT >= 33 &&
                    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    if (!prefs.getBoolean("update_notification_permission_prompted", false)) {
                        prefs.edit().putBoolean("update_notification_permission_prompted", true).apply()
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                } else {
                    StudymateUpdater.notifyIfNeeded(context, update)
                }
            }
        } catch (error: Exception) {
            android.util.Log.w("Studymate", "Automatic update check failed.", error)
        }
    }

    // --- Startup, deep links, home refresh ----------------------------------
    LaunchedEffect(Unit) {
        refreshDownloads()
        favoriteDriveIds = prefs.getStringSet("favorite_mega_ids", emptySet())?.toSet() ?: emptySet()
        if (backend.configured && callback == null) {
            busy = true
            try {
                backend.restore()?.let {
                    profile = it
                    resetTo(Screen(Routes.HOME, label = "Home"))
                }
            } catch (e: Exception) {
                message = "Could not restore your session. Please sign in.\n${errorMessage(e)}"
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(callback) {
        val incoming = callback ?: return@LaunchedEffect
        busy = true
        message = ""
        try {
            backend.completeCallback(incoming.second)
            if (incoming.first == "/recovery") {
                profile = null
                resetTo(Screen(Routes.WELCOME))
                push(Screen(Routes.RESET, label = "Set a new password"))
            } else {
                val confirmedProfile = backend.restore()
                if (confirmedProfile != null) {
                    profile = confirmedProfile
                    demo = false
                    resetTo(Screen(Routes.HOME, label = "Home"))
                    message = if (incoming.first == "/google") "Google sign-in successful." else "Email confirmed. You are signed in."
                } else {
                    profile = null
                    resetTo(Screen(Routes.LOGIN, label = "Sign in"))
                    message = if (incoming.first == "/google")
                        "Google sign-in completed. Please sign in to continue."
                    else
                        "Email confirmed. Please sign in to continue."
                }
            }
        } catch (e: Exception) {
            resetTo(Screen(Routes.LOGIN, label = "Sign in"))
            message = "The authentication link could not be verified.\n${errorMessage(e)}"
        } finally {
            busy = false
            clearCallback()
        }
    }

    LaunchedEffect(current.route, demo) {
        if (current.route == Routes.HOME && !demo && backend.configured && driveModules.isEmpty()) {
            try {
                driveModules = backend.driveModuleFolders()
                saveCachedDriveModules(prefs, driveModules)
                driveModulesLoaded = true
            } catch (_: Exception) {
                driveModules = emptyList()
            }
        }
    }

    // --- System back ---------------------------------------------------------
    BackHandler(enabled = true) {
        when {
            current.route == Routes.ONBOARDING -> completeOnboarding()
            stack.canGoBack() -> pop()
            current.route == Routes.HOME -> {
                val now = SystemClock.elapsedRealtime()
                if (now - exitArmedAt < 2200) {
                    (context as? Activity)?.finish()
                } else {
                    exitArmedAt = now
                    scope.launch { snackbarHostState.showSnackbar("Press back again to exit Scholentra") }
                }
            }
            else -> (context as? Activity)?.finish()
        }
    }

    // --- Scaffold ------------------------------------------------------------
    val authScreen = current.route in setOf(
        Routes.ONBOARDING, Routes.WELCOME, Routes.LOGIN, Routes.REGISTER, Routes.FORGOT, Routes.RESET
    )
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = !authScreen && !isImmersive(current.route),
        drawerContent = {
            HubNavigationDrawer(currentRoute = current.route, isAdmin = !demo && profile?.role == "admin") { action ->
                scope.launch { drawerState.close() }
                when (action) {
                    "home" -> switchTab(HubTab.Home)
                    "modules" -> openModulesTab()
                    "favorites" -> openFavorites()
                    "downloads" -> openDownloadsTab()
                    "guide" -> openStudentGuide()
                    "services" -> openServices()
                    "request" -> openRequest()
                    "reviews" -> openReviews()
                    "youtube" -> openYoutube()
                    "admin" -> openAdmin()
                    "contact" -> openContact()
                    "profile" -> openProfile()
                    "settings" -> openSettings()
                    "founder" -> push(Screen(Routes.FOUNDER, label = "About the founder"))
                }
            }
        }
    ) {
    Scaffold(
        containerColor = if (authScreen) Navy else Pale,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = if (isImmersive(current.route)) WindowInsets(0, 0, 0, 0) else ScaffoldDefaults.contentWindowInsets,
        bottomBar = {
            if (!authScreen && showsBottomBar(current.route)) {
                HubBottomBar(
                    selected = HubTab.of(current.route),
                    onSelect = { tab -> switchTab(tab) },
                    onSearch = { openSearch() }
                )
            }
        },
        topBar = {
            if (!authScreen && !isImmersive(current.route)) {
                HubTopBar(
                    title = current.label.ifBlank { defaultTitle(current.route) },
                    canBack = stack.canGoBack(),
                    onBack = { pop() },
                    onTitleClick = { switchTab(HubTab.Home) },
                    showSearch = current.route in setOf(
                        Routes.HOME, Routes.MODULES, Routes.COLLEGES, Routes.QUALIFICATIONS, Routes.MODULE_LIST
                    ),
                    onSearch = { openSearch() },
                    onRefresh = { refreshData(showResult = true) },
                    refreshing = refreshingData,
                    onMenuSelect = { action ->
                        when (action) {
                            "drawer" -> scope.launch { drawerState.open() }
                            "services" -> openServices()
                            "contact" -> openContact()
                            "profile" -> openProfile()
                            "settings" -> openSettings()
                            "guide" -> openStudentGuide()
                        }
                    }
                )
            }
        },

    ) { padding ->
        val pageModifier = Modifier.fillMaxSize().padding(padding)
        Box(pageModifier) {
            if (authScreen) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                listOf(Navy, NavySecondary, Navy)
                            )
                        )
                )
            } else {
                Box(Modifier.fillMaxSize().background(Pale))
                Image(
                    painter = painterResource(R.drawable.decor_wave),
                    contentDescription = null,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .fillMaxWidth(0.7f)
                        .padding(top = 6.dp),
                    alpha = 0.18f,
                    contentScale = ContentScale.FillWidth
                )
            }
            Column(Modifier.fillMaxSize()) {
                if (!backend.configured && !demo) {
                    Notice("Backend not configured. Sign-in and registration require a connected Supabase project.", true)
                }
                if (message.isNotBlank()) Notice(message, error = message.startsWith("Could not") ||
                    message.contains("failed", ignoreCase = true) ||
                    message.contains("could not", ignoreCase = true) ||
                    message.contains("rejected", ignoreCase = true) ||
                    message.contains("denied", ignoreCase = true))
                if (busy || refreshingData) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Blue)

                Box(Modifier.weight(1f).fillMaxWidth()) {
                stateHolder.SaveableStateProvider(current.key) {
                    when (current.route) {
                        Routes.ONBOARDING -> OnboardingScreen(onFinish = { completeOnboarding() })

                        Routes.WELCOME -> WelcomeScreen(
                            busy = busy,
                            onLogin = { push(Screen(Routes.LOGIN, label = "Sign in")) },
                            onRegister = { push(Screen(Routes.REGISTER, label = "Create account")) },
                            onGoogle = ::signInWithGoogle
                        )

                        Routes.LOGIN -> LoginScreen(
                            busy = busy,
                            onBack = { pop() },
                            onSubmit = { email, password ->
                                run {
                                    profile = backend.login(email, password)
                                    demo = false
                                    resetTo(Screen(Routes.HOME, label = "Home"))
                                }
                            },
                            onGoogle = ::signInWithGoogle,
                            onForgot = { push(Screen(Routes.FORGOT, label = "Forgot password")) },
                            onRegister = { push(Screen(Routes.REGISTER, label = "Create account")) }
                        )

                        Routes.REGISTER -> RegisterScreen(
                            busy = busy,
                            onBack = { pop() },
                            onSubmit = { name, email, password ->
                                run {
                                    val createdProfile = backend.register(name, email, password)
                                    if (createdProfile != null) {
                                        profile = createdProfile
                                        demo = false
                                        resetTo(Screen(Routes.HOME, label = "Home"))
                                        message = "Your account has been created."
                                    } else {
                                        resetTo(Screen(Routes.LOGIN, label = "Sign in"))
                                        message = "Registration submitted. Check your email for a confirmation link, then return here to sign in."
                                    }
                                }
                            },
                            onGoogle = ::signInWithGoogle,
                            onLogin = {
                                pop()
                                if (stack.current.route == Routes.WELCOME) push(Screen(Routes.LOGIN, label = "Sign in"))
                            }
                        )

                        Routes.FORGOT -> ForgotScreen(
                            busy = busy,
                            onBack = { pop() },
                            onSubmit = { email ->
                                run {
                                    backend.recover(email)
                                    message = "If the address is registered, recovery instructions will be sent. Open the link on this device to set a new password."
                                }
                            }
                        )

                        Routes.RESET -> ResetScreen(
                            busy = busy,
                            onSubmit = { password ->
                                run {
                                    backend.updatePassword(password)
                                    profile = null
                                    resetTo(Screen(Routes.LOGIN, label = "Sign in"))
                                    message = "Password updated. Please sign in with your new password."
                                }
                            }
                        )

                        Routes.HOME -> HomeScreen(
                            profile = profile,
                            avatarUri = avatarUri,
                            totalModuleCount = driveModules.size,
                            recentFolders = driveModules.take(6),
                            favoriteCount = favoriteDriveIds.size,
                            downloadCount = localDownloads.size,
                            onSearch = { openSearch() },
                            onOpenProfile = { openProfile() },
                            onOpenModules = { openModulesTab() },
                            onOpenFavorites = { openFavorites() },
                            onOpenDownloads = { openDownloadsTab() },
                            onOpenServices = { openServices() },
                            lastStudyTitle = lastStudyTitle,
                            lastStudySubtitle = lastStudySubtitle,
                            onContinueStudy = { continueStudy() },
                            onOpenFolder = { openFolder(it) },
                            onOpenReviews = { openReviews() },
                            onRequest = { openRequest() },
                            onContact = { openContact() },
                            onYoutube = { openYoutube() },
                            onStudentGuide = { openStudentGuide() },
                            onStudyPlanner = { openStudyPlanner() },
                            onAdmin = { openAdmin() }
                        )

                        Routes.MODULES -> ModulesScreen(
                            folders = driveModules,
                            favorites = favoriteDriveIds,
                            busy = busy && driveModules.isEmpty(),
                            errorMessage = message.takeIf { driveModules.isEmpty() },
                            online = online,
                            onOpenFolder = { openFolder(it) },
                            onToggleFavorite = { toggleFavorite(it) },
                            onRefresh = {
                                if (demo) driveModules = sampleDriveModules()
                                else {
                                    driveModules = emptyList()
                                    ensureDriveModules(force = true)
                                }
                            }
                        )

                        Routes.FOLDER -> {
                            val entry = current
                            val contents = folderContents[entry.arg.orEmpty()]
                            FolderScreen(
                                entry = entry,
                                contents = contents,
                                busy = loadingFolders[entry.arg.orEmpty()] == true,
                                errorMessage = folderErrors[entry.arg.orEmpty()],
                                online = online,
                                backend = backend,
                                moduleName = entry.trail.firstOrNull()?.name.orEmpty(),
                                downloadProgress = downloadProgress.toMap(),
                                activeDownloads = activeDownloadIds.toSet(),
                                pausedDownloads = pausedDownloadIds.toSet(),
                                canDownload = backend.configured && !demo,
                                onOpenSubfolder = { openSubfolder(entry, it) },
                                onOpenViewer = { downloadAndOpenMegaPdf(it, entry.trail.lastOrNull()?.id.orEmpty()) },
                                onDownload = { pdf -> downloadAndOpenMegaPdf(pdf, entry.trail.lastOrNull()?.id.orEmpty()) },
                                onSaveToDevice = { pdf -> saveMegaFileToDevice(pdf, entry.trail.lastOrNull()?.id.orEmpty()) },
                                onTogglePauseDownload = { id ->
                                    if (id in pausedDownloadIds) pausedDownloadIds.remove(id) else pausedDownloadIds.add(id)
                                },
                                onRetry = {
                                    folderContents.remove(entry.arg.orEmpty())
                                    entry.trail.lastOrNull()?.let { ensureFolderContents(it) }
                                },
                                onOpenParent = { pop() }
                            )
                        }

                        Routes.VIEWER -> ViewerScreen(
                            entry = current,
                            backend = backend,
                            onBack = { pop() },
                            onSaveToDevice = { file -> saveDownloadedPdfToDevice(file) },
                            onDownloaded = { _ -> refreshDownloads() }
                        )

                        Routes.DOWNLOADS -> DownloadsScreen(
                            files = localDownloads,
                            onOpen = { openDownloadedPdf(it) },
                            onSaveToDevice = { saveDownloadedPdfToDevice(it) },
                            onClear = { clearDownloads() }
                        )

                        Routes.SERVICES -> ServicesScreen(
                            onContact = { openContact() },
                            onRequest = { openRequest() },
                            onReviews = { openReviews() },
                            onYoutube = { openYoutube() },
                            onGuide = { openStudentGuide() }
                        )

                        Routes.CONTACT -> ContactScreen(openExternalLink = { openExternalLink(it) })

                        Routes.REQUEST -> RequestScreen(
                            busy = busy,
                            signedIn = profile != null,
                            demo = demo,
                            onSubmit = { code, name, qualification, notes ->
                                sendModuleRequest(code, name, qualification, notes)
                            }
                        )

                        Routes.REVIEWS -> {
                            val currentProfile = profile
                            if (currentProfile != null && !demo) {
                                ReviewsScreen(backend, currentProfile, onBack = { pop() })
                            } else {
                                Column(Modifier.fillMaxWidth().padding(Space.gutter)) {
                                    ScreenLead("Student reviews", "Sign in to submit feedback and read approved reviews.")
                                    Spacer(Modifier.height(Space.md))
                                    HubButton(label = "Sign in to continue", onClick = { push(Screen(Routes.LOGIN, label = "Sign in")) })
                                }
                            }
                        }

                        Routes.YOUTUBE -> YoutubeHubScreen(
                            featuredVideoUrl = featuredYoutubeUrl,
                            onOpenChannel = { openExternalLink("https://youtube.com/@perfectza") }
                        )

                        Routes.PROFILE -> ProfileScreen(
                            profile = profile,
                            isAdmin = !demo && profile?.role == "admin",
                            onFavorites = { openFavorites() },
                            onCatalogue = { openColleges() },
                            onSettings = { openSettings() },
                            onAdmin = { openAdmin() },
                            onSignOut = { signOut() },
                            avatarUri = avatarUri,
                            onChangeAvatar = { uri ->
                                avatarUri = uri
                                profile?.id?.let { prefs.edit().putString("avatar_uri_$it", uri).apply() }
                            },
                            onRemoveAvatar = {
                                profile?.id?.let { prefs.edit().remove("avatar_uri_$it").apply() }
                                avatarUri = ""
                            }
                        )

                        Routes.SETTINGS -> SettingsScreen(
                            profile = profile,
                            onClearDownloads = { clearDownloads() },
                            onPrivacyPolicy = { openPrivacyPolicy() },
                            onTermsOfService = { openTermsOfService() },
                            onStudentGuide = { openStudentGuide() },
                            onContactSupport = { openContact() },
                            onAboutCreator = { push(Screen(Routes.FOUNDER, label = "About the founder")) },
                            onCheckForUpdates = {
                                scope.launch {
                                    try {
                                        val update = StudymateUpdater.checkLatest()
                                        if (update == null) snackbarHostState.showSnackbar("Scholentra is up to date.")
                                        else {
                                            availableUpdate = update
                                            snackbarHostState.showSnackbar("Scholentra ${update.versionName} is available.")
                                        }
                                    } catch (_: Exception) {
                                        snackbarHostState.showSnackbar("Could not check for updates. Check your connection and try again.")
                                    }
                                }
                            },
                            onSignOut = { signOut() }
                        )

                        Routes.FOUNDER -> FounderProfileScreen()

                        Routes.PRIVACY -> PrivacyPolicyScreen()

                        Routes.TERMS -> TermsOfServiceScreen()

                        Routes.ADMIN -> {
                            if (!demo && profile?.role == "admin") {
                                AdminScreen(backend, onExit = { switchTab(HubTab.Home) })
                            } else {
                                Column(Modifier.fillMaxWidth().padding(Space.gutter)) {
                                    ScreenLead("Administrator", "Administrator access is required for this area.")
                                }
                            }
                        }

                        Routes.COLLEGES -> CollegesScreen(
                            colleges = colleges,
                            busy = busy && colleges.isEmpty(),
                            online = online,
                            onOpenCollege = { openCollege(it) },
                            onRetry = { ensureCatalogue(force = true) }
                        )

                        Routes.QUALIFICATIONS -> {
                            val collegeQualifications = if (demo) {
                                listOf(Qualification("sample", "Diploma in Business Studies", "Sample qualification for navigation testing.", true, current.arg.orEmpty()))
                            } else {
                                qualifications.filter { it.collegeId == current.arg.orEmpty() }
                            }
                            QualificationsScreen(
                                collegeName = current.label,
                                qualifications = collegeQualifications,
                                busy = busy && !catalogueLoaded,
                                online = online,
                                onOpenQualification = { openQualification(it) },
                                onRetry = { ensureCatalogue(force = true) }
                            )
                        }

                        Routes.MODULE_LIST -> {
                            val qualificationModules = if (demo) {
                                listOf(
                                    Module("sample-1", "Introduction to Management", "BUS101", "Sample module for navigation testing.", true, qualificationId = current.arg.orEmpty()),
                                    Module("sample-2", "Business Communication", "BUS102", "Sample module for navigation testing.", true, qualificationId = current.arg.orEmpty())
                                )
                            } else {
                                allModules.filter { it.qualificationId == current.arg.orEmpty() }
                            }
                            ModuleListScreen(
                                qualificationTitle = current.label,
                                modules = qualificationModules,
                                busy = busy && !catalogueLoaded,
                                online = online,
                                onOpenModule = { openModuleRecord(it) },
                                onRetry = { ensureCatalogue(force = true) }
                            )
                        }

                        Routes.MODULE_RECORD -> {
                            val module = allModules.firstOrNull { it.id == current.arg } ?: demoModuleOrNull(current.arg)
                            if (module != null) {
                                ModuleRecordScreen(
                                    module = module,
                                    documents = documentsByModule[module.id],
                                    busy = loadingDocuments[module.id] == true && documentsByModule[module.id] == null,
                                    online = online,
                                    downloadProgress = downloadProgress.toMap(),
                                    activeDownloads = activeDownloadIds.toSet(),
                                    canDownload = backend.configured && !demo,
                                    onDownloadDocument = { downloadAndOpenDocument(it) },
                                    onOpenLink = { openExternalLink(it) }
                                )
                            } else {
                                Column(Modifier.fillMaxWidth().padding(Space.gutter)) {
                                    ScreenLead("Module", "This module is no longer in the catalogue.")
                                    Spacer(Modifier.height(Space.md))
                                    HubButton(label = "Back", onClick = { pop() }, variant = HubButtonVariant.Secondary, fullWidth = false)
                                }
                            }
                        }

                        Routes.SEARCH -> SearchScreen(
                            colleges = colleges,
                            qualifications = qualifications,
                            modules = allModules,
                            driveFolders = driveModules,
                            loaded = catalogueLoaded && (driveModulesLoaded || demo),
                            busy = busy,
                            online = online,
                            onOpenCollege = { openCollege(it) },
                            onOpenQualification = { openQualification(it) },
                            onOpenModule = { openModuleRecord(it) },
                            onOpenDriveFolder = { openFolder(it) },
                            onSearchDocuments = { if (demo) emptyList() else backend.searchStudyDocuments(it) },
                            onRetry = { ensureCatalogue(force = true); ensureDriveModules(force = true) }
                        )

                        Routes.STUDENT_GUIDE -> StudentGuideScreen(openExternalLink = ::openExternalLink)

                        Routes.FAVORITES -> FavoritesScreen(
                            allFolders = driveModules,
                            favorites = favoriteDriveIds,
                            onOpen = { openFolder(it) },
                            onToggleFavorite = { toggleFavorite(it) },
                            onBrowse = { openModulesTab() }
                        )

                        else -> Column(Modifier.fillMaxWidth().padding(Space.gutter)) {
                            ScreenLead("Scholentra", "This screen is not available.")
                            Spacer(Modifier.height(Space.md))
                            HubButton(label = "Go home", onClick = { resetTo(Screen(Routes.HOME, label = "Home")) })
                        }
                    }
                }
                }
            }
            if (!authScreen && current.route == Routes.HOME) {
                HubFloatingContact(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp),
                    openExternalLink = ::openExternalLink
                )
            }
        }
    }
    }
    availableUpdate?.let { update ->
        AlertDialog(
            onDismissRequest = { if (!updateBusy) { dismissedUpdateVersion = update.versionName; prefs.edit().putString("dismissed_update_version", update.versionName).apply(); availableUpdate = null } },
            title = { Text("Scholentra update available") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Version " + update.versionName + " is ready to install.")
                    if (update.notes.isNotBlank()) Text(update.notes, style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                    if (updateBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (updateMessage.isNotBlank()) Text(updateMessage, color = androidx.compose.material3.MaterialTheme.colorScheme.error)
                    Text("Android will ask you to confirm installation. Scholentra cannot silently replace an installed app outside Google Play.")
                }
            },
            confirmButton = {
                TextButton(enabled = !updateBusy, onClick = {
                    val existing = downloadedUpdateApk
                    if (existing != null && StudymateUpdater.isValidDownloadedApk(context, existing, update)) {
                        try {
                            if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
                                context.startActivity(StudymateUpdater.installPermissionIntent(context))
                                updateMessage = "Allow installs from Scholentra in Android settings, return here, then tap Install update."
                            } else {
                                StudymateUpdater.install(context, existing, update)
                            }
                        } catch (error: Exception) {
                            updateMessage = error.message ?: "Could not start the Android installer."
                        }
                    } else {
                        scope.launch {
                            updateBusy = true
                            updateMessage = "Downloading update…"
                            downloadedUpdateApk = null
                            try {
                                val apk = StudymateUpdater.download(context, update)
                                downloadedUpdateApk = apk
                                updateMessage = "Download complete and verified. Tap Install update to continue."
                            } catch (error: Exception) {
                                updateMessage = error.message ?: "The update could not be downloaded."
                            } finally {
                                updateBusy = false
                            }
                        }
                    }
                }) { Text(if (downloadedUpdateApk != null && StudymateUpdater.isValidDownloadedApk(context, downloadedUpdateApk!!, update)) "Install update" else "Download update") }
            },
            dismissButton = {
                TextButton(enabled = !updateBusy, onClick = { dismissedUpdateVersion = update.versionName; availableUpdate = null }) { Text("Later") }
            }
        )
    }
}

private fun loadCachedDriveModules(prefs: android.content.SharedPreferences): List<DriveModuleFolder> = try {
    val rows = org.json.JSONArray(prefs.getString("mega_modules_cache", "[]"))
    (0 until rows.length()).map { index ->
        val row = rows.getJSONObject(index)
        DriveModuleFolder(row.getString("id"), row.getString("name"), row.optString("modifiedAt"))
    }
} catch (_: Exception) { emptyList() }

private fun saveCachedDriveModules(prefs: android.content.SharedPreferences, folders: List<DriveModuleFolder>) {
    val rows = org.json.JSONArray()
    folders.forEach { folder ->
        rows.put(org.json.JSONObject().put("id", folder.id).put("name", folder.name).put("modifiedAt", folder.modifiedAt))
    }
    prefs.edit().putString("mega_modules_cache", rows.toString())
        .putLong("mega_modules_cache_time", System.currentTimeMillis()).apply()
}

private fun loadCachedFolderContents(prefs: android.content.SharedPreferences, folderId: String): DriveFolderContents? {
    return try {
        val raw = prefs.getString("mega_folder_cache_" + folderId, null) ?: return null
        val root = org.json.JSONObject(raw)
        val folders = root.optJSONArray("folders") ?: org.json.JSONArray()
        val pdfs = root.optJSONArray("pdfs") ?: org.json.JSONArray()
        DriveFolderContents(
            (0 until folders.length()).map { index ->
                val item = folders.getJSONObject(index)
                DriveModuleFolder(item.getString("id"), item.getString("name"), item.optString("modifiedAt"))
            },
            (0 until pdfs.length()).map { index ->
                val item = pdfs.getJSONObject(index)
                DriveFolderPdf(item.getString("id"), item.getString("name"), item.optString("sizeBytes"), item.optString("modifiedAt"))
            }
        )
    } catch (_: Exception) { null }
}

private fun saveCachedFolderContents(prefs: android.content.SharedPreferences, folderId: String, contents: DriveFolderContents) {
    val folders = org.json.JSONArray()
    contents.folders.forEach { folders.put(org.json.JSONObject().put("id", it.id).put("name", it.name).put("modifiedAt", it.modifiedAt)) }
    val pdfs = org.json.JSONArray()
    contents.pdfs.forEach { pdfs.put(org.json.JSONObject().put("id", it.id).put("name", it.name).put("sizeBytes", it.sizeBytes).put("modifiedAt", it.modifiedAt)) }
    prefs.edit().putString("mega_folder_cache_" + folderId, org.json.JSONObject().put("folders", folders).put("pdfs", pdfs).toString())
        .putLong("folder_cache_time_" + folderId, System.currentTimeMillis()).apply()
}

private data class CachedCatalogue(
    val colleges: List<College>,
    val qualifications: List<Qualification>,
    val modules: List<Module>
)

private fun loadCachedCatalogue(prefs: android.content.SharedPreferences): CachedCatalogue? {
    return try {
    val raw = prefs.getString("catalogue_cache_v1", null) ?: return null
    val root = org.json.JSONObject(raw)
    val collegesJson = root.optJSONArray("colleges") ?: return null
    val qualificationsJson = root.optJSONArray("qualifications") ?: return null
    val modulesJson = root.optJSONArray("modules") ?: return null
    val colleges = (0 until collegesJson.length()).map { i ->
        val row = collegesJson.getJSONObject(i)
        College(row.getString("id"), row.getString("name"))
    }
    val qualifications = (0 until qualificationsJson.length()).map { i ->
        val row = qualificationsJson.getJSONObject(i)
        Qualification(
            row.getString("id"), row.getString("title"), row.optString("description"),
            row.optBoolean("published"), row.optString("collegeId"), row.optString("qualificationCode"),
            row.optString("level"), if (row.isNull("academicYear")) null else row.optInt("academicYear"),
            row.optString("officialUrl")
        )
    }
    val modules = (0 until modulesJson.length()).map { i ->
        val row = modulesJson.getJSONObject(i)
        Module(
            row.getString("id"), row.getString("title"), row.optString("code"), row.optString("description"),
            row.optBoolean("published"), if (row.isNull("credits")) null else row.optInt("credits"),
            if (row.isNull("nqfLevel")) null else row.optInt("nqfLevel"), row.optString("semester"),
            if (row.isNull("academicYear")) null else row.optInt("academicYear"),
            row.optString("officialUrl"), row.optString("qualificationId")
        )
    }
    CachedCatalogue(colleges, qualifications, modules)
    } catch (_: Exception) { null }
}

private fun saveCachedCatalogue(
    prefs: android.content.SharedPreferences,
    colleges: List<College>,
    qualifications: List<Qualification>,
    modules: List<Module>
) {
    val collegeRows = org.json.JSONArray()
    colleges.forEach { collegeRows.put(org.json.JSONObject().put("id", it.id).put("name", it.name)) }
    val qualificationRows = org.json.JSONArray()
    qualifications.forEach { item ->
        qualificationRows.put(org.json.JSONObject()
            .put("id", item.id).put("title", item.title).put("description", item.description)
            .put("published", item.published).put("collegeId", item.collegeId)
            .put("qualificationCode", item.qualificationCode).put("level", item.level)
            .put("academicYear", item.academicYear ?: org.json.JSONObject.NULL).put("officialUrl", item.officialUrl))
    }
    val moduleRows = org.json.JSONArray()
    modules.forEach { item ->
        moduleRows.put(org.json.JSONObject()
            .put("id", item.id).put("title", item.title).put("code", item.code)
            .put("description", item.description).put("published", item.published)
            .put("credits", item.credits ?: org.json.JSONObject.NULL).put("nqfLevel", item.nqfLevel ?: org.json.JSONObject.NULL)
            .put("semester", item.semester).put("academicYear", item.academicYear ?: org.json.JSONObject.NULL)
            .put("officialUrl", item.officialUrl).put("qualificationId", item.qualificationId))
    }
    val payload = org.json.JSONObject().put("colleges", collegeRows)
        .put("qualifications", qualificationRows).put("modules", moduleRows)
    prefs.edit().putString("catalogue_cache_v1", payload.toString())
        .putLong("catalogue_cache_time", System.currentTimeMillis()).apply()
}

private fun loadCachedDocuments(
    prefs: android.content.SharedPreferences,
    moduleId: String
): List<Document>? {
    return try {
    val raw = prefs.getString("documents_cache_" + moduleId, null) ?: return null
    val rows = org.json.JSONArray(raw)
    (0 until rows.length()).map { i ->
        val row = rows.getJSONObject(i)
        Document(
            row.getString("id"), row.getString("title"), row.optString("description"),
            row.optBoolean("published"), row.optString("category", "Other Study Materials"),
            if (row.isNull("academicYear")) null else row.optInt("academicYear"), row.optString("semester")
        )
    }
    } catch (_: Exception) { null }
}

private fun saveCachedDocuments(
    prefs: android.content.SharedPreferences,
    moduleId: String,
    documents: List<Document>
) {
    val rows = org.json.JSONArray()
    documents.forEach { item ->
        rows.put(org.json.JSONObject().put("id", item.id).put("title", item.title)
            .put("description", item.description).put("published", item.published)
            .put("category", item.category).put("academicYear", item.academicYear ?: org.json.JSONObject.NULL)
            .put("semester", item.semester))
    }
    prefs.edit().putString("documents_cache_" + moduleId, rows.toString())
        .putLong("documents_cache_time_" + moduleId, System.currentTimeMillis()).apply()
}

private fun sampleDriveModules(): List<DriveModuleFolder> = listOf(
    DriveModuleFolder("sample-for3701", "FOR3701", "2026-01-10T10:00:00Z"),
    DriveModuleFolder("sample-cmp3701", "CMP3701", "2026-01-11T10:00:00Z"),
    DriveModuleFolder("sample-mac3701", "MAC3701", "2026-01-12T10:00:00Z")
)

private fun demoModuleOrNull(id: String?): Module? = if (id == null) null else Module(
    id = id,
    title = "Sample module",
    code = "BUS101",
    description = "Sample module for navigation testing.",
    published = true,
    qualificationId = "sample"
)
