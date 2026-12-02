package org.studentmodulehub.app

import android.os.Bundle
import android.app.Activity
import android.graphics.Bitmap
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var callback by mutableStateOf<Pair<String, String>?>(null)
    private fun receive(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme == "org.studentmodulehub.app" && uri.host == "auth" && uri.path in listOf("/confirm", "/recovery", "/google")) {
            uri.getQueryParameter("code")?.let { callback = uri.path.orEmpty() to it }
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        receive(intent)
        val backend = Backend(applicationContext)
        setContent { StudentModuleHubTheme { HubApp(backend, callback) { callback = null } } }
    }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); receive(intent) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HubApp(backend: Backend, callback: Pair<String, String>?, clearCallback: () -> Unit) {
    var screen by remember { mutableStateOf("welcome") }
    var profile by remember { mutableStateOf<Profile?>(null) }
    var demo by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var qualification by remember { mutableStateOf<Qualification?>(null) }
    var selectedCollege by remember { mutableStateOf<College?>(null) }
    var colleges by remember { mutableStateOf<List<College>>(emptyList()) }
    var catalogueSearch by remember { mutableStateOf("") }
    var requestModuleCode by remember { mutableStateOf("") }
    var requestModuleName by remember { mutableStateOf("") }
    var requestQualification by remember { mutableStateOf("") }
    var requestNotes by remember { mutableStateOf("") }
    var featuredYoutubeUrl by remember { mutableStateOf("") }
    var qualifications by remember { mutableStateOf<List<Qualification>>(emptyList()) }
    var modules by remember { mutableStateOf<List<Module>>(emptyList()) }
    var documents by remember { mutableStateOf<List<Document>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var searchColleges by remember { mutableStateOf<List<College>>(emptyList()) }
    var searchQualifications by remember { mutableStateOf<List<Qualification>>(emptyList()) }
    var searchModules by remember { mutableStateOf<List<Module>>(emptyList()) }
    var localDownloads by remember { mutableStateOf<List<File>>(emptyList()) }
    var driveModules by remember { mutableStateOf<List<DriveModuleFolder>>(emptyList()) }
    var favoriteDriveIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var recentDriveModules by remember { mutableStateOf<List<DriveModuleFolder>>(emptyList()) }
    var selectedDriveModule by remember { mutableStateOf<DriveModuleFolder?>(null) }
    var drivePdfs by remember { mutableStateOf<List<DriveFolderPdf>>(emptyList()) }
    var driveSubfolders by remember { mutableStateOf<List<DriveModuleFolder>>(emptyList()) }
    var driveCurrentFolder by remember { mutableStateOf<DriveModuleFolder?>(null) }
    var driveFolderTrail by remember { mutableStateOf<List<DriveModuleFolder>>(emptyList()) }
    var driveDisplayMode by remember { mutableStateOf("grid") }
    var drivePdfPage by remember { mutableStateOf(0) }
    var downloadProgress by remember { mutableStateOf<Map<String, Pair<Long, Long>>>(emptyMap()) }
    var activeDownloadIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    fun clearMessage() { message = "" }
    fun go(value: String) { clearMessage(); screen = value }
    fun errorMessage(e: Exception): String {
        val detail = generateSequence<Throwable>(e) { it.cause }
            .take(3)
            .joinToString(" → ") { cause ->
                val type = cause::class.simpleName ?: "Error"
                val description = cause.message?.replace(Regex("\\s+"), " ")?.take(180).orEmpty()
                if (description.isBlank()) type else "$type: $description"
            }
        val summary = when (e) {
            is BackendException -> when (e.code) {
                400, 401 -> "The request was rejected. Check the account details and Supabase settings."
                403 -> "Supabase denied access. Check the account permissions and database policies."
                429 -> "Too many requests. Wait a moment and try again."
                else -> "Supabase returned HTTP ${e.code}."
            }
            is java.net.UnknownHostException -> "The phone could not find the Supabase server. Check the URL and internet connection."
            is java.net.ConnectException -> "The phone could not connect to the Supabase server."
            is java.net.SocketTimeoutException -> "The Supabase request timed out."
            is java.io.IOException -> "A network request failed."
            else -> "The operation failed."
        }
        return "$summary\\nTechnical detail: ${detail.ifBlank { "No additional error details were provided." }}"
    }
    fun run(action: suspend () -> Unit) {
        if (busy) return
        busy = true; clearMessage()
        scope.launch { try { action() } catch (e: Exception) { message = errorMessage(e) } finally { busy = false } }
    }
    fun signInWithGoogle() {
        if (!backend.configured) {
            message = "Google sign-in is not configured yet."
            return
        }
        val activity = context as? Activity
        if (activity == null) {
            message = "Google sign-in could not start from this screen. Please try again."
            return
        }
        run {
            profile = backend.signInWithGoogle(activity)
            demo = false
            screen = "home"
            message = "Google sign-in successful."
        }
    }
    fun openQualifications() {
        go("colleges"); catalogueSearch = ""; colleges = emptyList()
        if (demo) colleges = listOf(College("SAMPLE", "Sample College"))
        else run { colleges = backend.colleges() }
    }
    fun openCollege(college: College) {
        selectedCollege = college; go("qualifications"); catalogueSearch = ""; qualifications = emptyList()
        if (demo) qualifications = listOf(Qualification("sample", "Diploma in Business Studies", "Sample qualification for navigation testing.", true, college.id))
        else run { qualifications = backend.qualifications(college.id) }
    }
    fun openModules(q: Qualification) {
        qualification = q; go("modules"); modules = emptyList()
        if (demo) modules = listOf(Module("sample-1", "Introduction to Management", "BUS101", "Sample module for navigation testing.", true, qualificationId = q.id), Module("sample-2", "Business Communication", "BUS102", "Sample module for navigation testing.", true, qualificationId = q.id))
        else run { modules = backend.modules(q.id) }
    }
    fun openDriveModules() {
        go("driveModules"); catalogueSearch = ""; driveModules = emptyList()
        if (!demo) run { driveModules = backend.driveModuleFolders() }
    }
    fun toggleFavorite(folder: DriveModuleFolder) {
        val next = if (folder.id in favoriteDriveIds) favoriteDriveIds - folder.id else favoriteDriveIds + folder.id
        favoriteDriveIds = next
        context.getSharedPreferences("student_hub_preferences", android.content.Context.MODE_PRIVATE)
            .edit().putStringSet("favorite_drive_ids", next).apply()
    }
    fun openFavorites() {
        go("favorites")
        if (driveModules.isEmpty() && !demo) run { driveModules = backend.driveModuleFolders() }
    }
    fun loadDriveFolderContents(folder: DriveModuleFolder) {
        driveCurrentFolder = folder
        go("driveModuleDetail")
        drivePdfs = emptyList()
        driveSubfolders = emptyList()
        catalogueSearch = ""
        if (!demo) run {
            val contents = backend.driveFolderContents(folder.id)
            drivePdfs = contents.pdfs
            driveSubfolders = contents.folders
        }
    }
    fun openDriveModule(folder: DriveModuleFolder) {
        selectedDriveModule = folder
        driveFolderTrail = listOf(folder)
        loadDriveFolderContents(folder)
    }
    fun openDriveSubfolder(folder: DriveModuleFolder) {
        driveFolderTrail = driveFolderTrail + folder
        loadDriveFolderContents(folder)
    }
    fun backDriveFolder() {
        if (driveFolderTrail.size > 1) {
            driveFolderTrail = driveFolderTrail.dropLast(1)
            loadDriveFolderContents(driveFolderTrail.last())
        } else go("driveModules")
    }
    fun openSearch() = openDriveModules()
    fun openModuleRequest() {
        requestModuleCode = ""; requestModuleName = ""; requestQualification = ""; requestNotes = ""
        go("moduleRequest")
    }
    fun openContactPage() = go("contact")
    fun openYoutubeHub() {
        go("youtube")
        featuredYoutubeUrl = ""
        if (!demo && backend.configured) run { featuredYoutubeUrl = backend.youtubeFeaturedVideo() }
    }
    fun openExternalLink(url: String) {
        try { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
        catch (_: Exception) { message = "No app is available to open this link." }
    }
    fun sendModuleRequest() {
        val current = profile
        if (current == null) {
            message = "Please sign in before requesting a module."
        } else if (requestModuleCode.isBlank() || requestModuleName.isBlank()) {
            message = "Enter both the module code and module name."
        } else {
            run {
                backend.submitModuleRequest(current.id, requestModuleCode, requestModuleName, requestQualification, requestNotes)
                message = "Your module request has been saved. Your email app will open so you can send the notification."
                val subject = "Student Module Hub - Module request: ${requestModuleCode.trim()}"
                val body = "Module code: ${requestModuleCode.trim()}\nModule name: ${requestModuleName.trim()}\nQualification: ${requestQualification.trim()}\nAdditional details: ${requestNotes.trim()}\nStudent email: ${current.email}"
                val mailUri = android.net.Uri.parse("mailto:msanindumiso@gmail.com?subject=${android.net.Uri.encode(subject)}&body=${android.net.Uri.encode(body)}")
                try { context.startActivity(Intent(Intent.ACTION_SENDTO, mailUri)) } catch (_: Exception) {
                    message = "Your request has been saved, but no email app was found. You can contact the administrator using Contact & Support."
                }
                screen = "home"
            }
        }
    }
    // The original credited stock photograph has been replaced by an original bundled illustration.
    LaunchedEffect(Unit) {
        favoriteDriveIds = context.getSharedPreferences("student_hub_preferences", android.content.Context.MODE_PRIVATE)
            .getStringSet("favorite_drive_ids", emptySet())?.toSet() ?: emptySet()
        if (backend.configured && callback == null) {
            busy = true
            try { backend.restore()?.let { profile = it; screen = "home" } } catch (e: Exception) { message = "Could not restore your session. Please sign in.\\n${errorMessage(e)}" }
            finally { busy = false }
        }
    }
    LaunchedEffect(callback) {
        val incoming = callback ?: return@LaunchedEffect
        busy = true; message = ""
        try {
            backend.completeCallback(incoming.second)
            if (incoming.first == "/recovery") { profile = null; screen = "resetPassword" }
            else {
                val confirmedProfile = backend.restore()
                if (confirmedProfile != null) {
                    profile = confirmedProfile
                    demo = false
                    screen = "home"
                    message = if (incoming.first == "/google") "Google sign-in successful." else "Email confirmed. You are signed in."
                } else {
                    profile = null
                    screen = "login"
                    message = if (incoming.first == "/google") "Google sign-in completed. Please sign in to continue." else "Email confirmed. Please sign in to continue."
                }
            }
        } catch (e: Exception) { screen = "login"; message = "The authentication link could not be verified.\\n${errorMessage(e)}" }
        finally { busy = false; clearCallback() }
    }
    LaunchedEffect(screen, demo) {
        if (screen == "home" && !demo && backend.configured) {
            try { recentDriveModules = backend.driveModuleFolders().take(6) } catch (_: Exception) { recentDriveModules = emptyList() }
        }
    }
    BackHandler(enabled = screen != "welcome" && !busy) {
        when (screen) {
            "login", "register", "forgot" -> go("welcome")
            "resetPassword" -> { run { backend.logout(); profile = null; screen = "login" } }
            "pdfPreview" -> go("driveModuleDetail")
            "driveModuleDetail" -> backDriveFolder()
            "moduleRequest", "contact", "youtube", "driveModules", "favorites", "colleges", "qualifications", "modules", "moduleDetail", "profile", "admin", "search", "downloads", "reviews" -> go("home")
            "home" -> if (demo) { demo = false; go("welcome") } else go("profile")
            else -> go("welcome")
        }
    }
    var selectedModule by remember { mutableStateOf<Module?>(null) }
    var selectedPreviewPdf by remember { mutableStateOf<DriveFolderPdf?>(null) }
    fun openDownloads() {
        go("downloads")
        val folder = File(context.cacheDir, "study-materials")
        localDownloads = folder.listFiles()?.filter { it.isFile && it.extension.equals("pdf", true) }?.sortedByDescending { it.lastModified() } ?: emptyList()
    }
    fun openDownloadedPdf(file: File) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }
    fun downloadAndOpenDrivePdf(pdf: DriveFolderPdf) {
        val folderId = driveCurrentFolder?.id ?: selectedDriveModule?.id ?: return
        run {
            val id = pdf.id
            val folder = File(context.cacheDir, "study-materials").apply { mkdirs() }
            val safeName = pdf.name.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(150).ifBlank { "study-material.pdf" }
            val file = File(folder, safeName)
            activeDownloadIds = activeDownloadIds + id
            downloadProgress = downloadProgress + (id to (0L to (pdf.sizeBytes.toLongOrNull() ?: -1L)))
            try {
                backend.downloadDrivePdf(id, folderId, file) { received, total ->
                    downloadProgress = downloadProgress + (id to (received to total))
                }
                downloadProgress = downloadProgress + (id to (file.length() to file.length()))
                localDownloads = (listOf(file) + localDownloads.filterNot { it.absolutePath == file.absolutePath }).take(30)
                openDownloadedPdf(file)
            } catch (error: Exception) {
                downloadProgress = downloadProgress - id
                throw error
            } finally {
                activeDownloadIds = activeDownloadIds - id
            }
        }
    }
    fun downloadAndOpenDocument(doc: Document) {
        run {
            val id = doc.id
            val folder = File(context.cacheDir, "study-materials").apply { mkdirs() }
            val safeName = doc.title.replace(Regex("[^A-Za-z0-9._-]"), "_").take(90).ifBlank { "study-material" } + ".pdf"
            val file = File(folder, safeName)
            activeDownloadIds = activeDownloadIds + id
            downloadProgress = downloadProgress + (id to (0L to -1L))
            try {
                backend.downloadMaterial(id, file) { received, total ->
                    downloadProgress = downloadProgress + (id to (received to total))
                }
                downloadProgress = downloadProgress + (id to (file.length() to file.length()))
                localDownloads = (listOf(file) + localDownloads.filterNot { it.absolutePath == file.absolutePath }).take(30)
                openDownloadedPdf(file)
            } catch (error: Exception) {
                downloadProgress = downloadProgress - id
                throw error
            } finally {
                activeDownloadIds = activeDownloadIds - id
            }
        }
    }
    val photoScreens = listOf("welcome", "login", "register", "forgot", "resetPassword")
    Scaffold(containerColor = if (screen in photoScreens) Navy else Pale, topBar = {
        if (screen !in photoScreens) {
            CenterAlignedTopAppBar(
                title = { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Image(painter = painterResource(R.mipmap.ic_hub), contentDescription = null, modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
                    Text("Student Module Hub", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                } },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Navy, titleContentColor = Color.White, actionIconContentColor = Gold),
                actions = { IconButton(onClick = ::openSearch) { Icon(Icons.Filled.Search, contentDescription = "Search modules", tint = Gold) } }
            )
        }
    }, bottomBar = {
        if (screen in listOf("home", "driveModules", "driveModuleDetail", "pdfPreview", "downloads", "profile", "admin")) {
            NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
                val itemColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Gold,
                    selectedTextColor = Navy,
                    indicatorColor = PaleGold,
                    unselectedIconColor = Muted,
                    unselectedTextColor = Muted
                )
                NavigationBarItem(selected = screen == "home", onClick = { go("home") }, icon = { Icon(Icons.Filled.Home, contentDescription = "Home") }, label = { Text("Home") }, colors = itemColors)
                NavigationBarItem(selected = screen in listOf("driveModules", "driveModuleDetail", "colleges", "qualifications", "modules", "moduleDetail"), onClick = ::openDriveModules, icon = { Icon(Icons.Filled.Search, contentDescription = "Search modules") }, label = { Text("Search") }, colors = itemColors)
                NavigationBarItem(selected = screen == "downloads", onClick = ::openDownloads, icon = { Icon(Icons.Filled.Download, contentDescription = "Downloads") }, label = { Text("Downloads") }, colors = itemColors)
                NavigationBarItem(selected = screen == "profile" || screen == "admin", onClick = { go("profile") }, icon = { Icon(Icons.Filled.Person, contentDescription = "Profile") }, label = { Text("Profile") }, colors = itemColors)
            }
        }
    }) { padding ->
        val pageModifier = if (screen == "pdfPreview") Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp, vertical = 16.dp) else Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 16.dp)
        Box(Modifier.fillMaxSize()) {
            if (screen in photoScreens) {
                val background = if (screen == "welcome") R.drawable.graduation_background else R.drawable.splash_academic
                Image(painter = painterResource(background), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Navy.copy(alpha = 0.88f), Navy.copy(alpha = 0.55f), Navy.copy(alpha = 0.93f)))))
            } else {
                Box(Modifier.fillMaxSize().background(Pale))
                Image(
                    painter = painterResource(R.drawable.decor_wave),
                    contentDescription = null,
                    modifier = Modifier.align(Alignment.TopEnd).fillMaxWidth(0.7f).padding(top = 6.dp),
                    alpha = 0.32f,
                    contentScale = ContentScale.FillWidth
                )
            }
            Column(pageModifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (demo) Notice("SAMPLE MODE · No account or live data", false)
            if (!backend.configured && !demo) Notice("Backend not configured. Sign-in and registration require a connected Supabase project.", false)
            if (message.isNotBlank()) Notice(message, true)
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            when (screen) {
                "welcome" -> {
                    Spacer(Modifier.height(26.dp)); Brand(onDark = true)
                    Spacer(Modifier.height(12.dp))
                    Text("Your studies,\nall in one place.", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = Color.White)
                    Text("A simple place to find your study modules and learning materials.", style = MaterialTheme.typography.bodyLarge, color = SoftGold)
                    GoldDivider()
                    Spacer(Modifier.height(4.dp))
                    Button(onClick = { go("login") }, modifier = Modifier.fillMaxWidth(), enabled = !busy, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Navy)) { Text("Student sign in", fontWeight = FontWeight.Bold) }
                    OutlinedButton(onClick = { go("register") }, modifier = Modifier.fillMaxWidth(), enabled = !busy, colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White), border = androidx.compose.foundation.BorderStroke(1.dp, SoftGold)) { Text("Create an account") }
                    OutlinedButton(onClick = ::signInWithGoogle, modifier = Modifier.fillMaxWidth(), enabled = !busy, colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White), border = androidx.compose.foundation.BorderStroke(1.dp, SoftGold)) { Text("Continue with Google") }
                    TextButton(onClick = { demo = true; profile = null; go("home") }, modifier = Modifier.fillMaxWidth(), enabled = !busy, colors = ButtonDefaults.textButtonColors(contentColor = SoftGold)) { Text("Explore sample screens") }
                    Text("Sample mode is for interface testing only. No account is created or signed in.", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.72f))
                }
                "login" -> AuthScreen("Welcome back", "Sign in to continue your studies.", "Sign in", busy, false, onBack = { go("welcome") }, onSubmit = { _, email, pass ->
                    run { profile = backend.login(email, pass); demo = false; screen = "home" }
                }, onGoogle = ::signInWithGoogle, onSecondary = { go("forgot") }, secondary = "Forgot password?")
                "register" -> AuthScreen("Create account", "Start your learning journey.", "Create account", busy, true, onBack = { go("welcome") }, onSubmit = { name, email, pass ->
                    run {
                        val createdProfile = backend.register(name, email, pass)
                        if (createdProfile != null) {
                            profile = createdProfile
                            demo = false
                            screen = "home"
                            message = "Your account has been created."
                        } else {
                            screen = "login"
                            message = "Registration submitted. Check your email for a confirmation link, then return here to sign in."
                        }
                    }
                }, onGoogle = ::signInWithGoogle, onSecondary = { go("login") }, secondary = "Already have an account? Sign in")
                "forgot" -> ForgotScreen(busy, onBack = { go("login") }, onSubmit = { email ->
                    run { backend.recover(email); message = "If the address is registered, recovery instructions will be sent. Open the link on this device to set a new password." }
                })
                "resetPassword" -> ResetScreen(busy, onSubmit = { password ->
                    run { backend.updatePassword(password); profile = null; screen = "login"; message = "Password updated. Please sign in with your new password." }
                })
                "home" -> {
                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)) {
                        Box(Modifier.fillMaxWidth().height(238.dp)) {
                            Image(painter = painterResource(R.drawable.graduation_background), contentDescription = "Graduate looking toward the university campus", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Navy.copy(alpha = 0.9f), Navy.copy(alpha = 0.38f), Navy.copy(alpha = 0.92f)))))
                            Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.SpaceBetween) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Image(painter = painterResource(R.mipmap.ic_hub), contentDescription = null, modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, Gold.copy(alpha = 0.7f), RoundedCornerShape(14.dp)), contentScale = ContentScale.Crop)
                                    Column {
                                        Text("STUDENT", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        Text("MODULE HUB", color = Gold, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                                        Text("Learn • Access • Succeed", color = SoftGold, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(if (demo) "Hello, Student!" else "Hello, ${profile?.name?.substringBefore(' ')?.ifBlank { "Student" } ?: "Student"}!", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                    Text("Your learning journey starts here.", color = SoftGold, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                    Card(onClick = ::openDriveModules, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)) {
                        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Box(Modifier.size(54.dp).background(PaleGold, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                                Image(painter = painterResource(R.drawable.ic_symbol_book), contentDescription = null, modifier = Modifier.size(34.dp))
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("YOUR STUDY LIBRARY", color = AccentText, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
                                Text(if (recentDriveModules.isEmpty()) "All your learning materials in one place" else "${recentDriveModules.size} recently updated module folders", style = MaterialTheme.typography.titleMedium, color = Navy, fontWeight = FontWeight.Bold)
                                Text("Notes, tutorial letters, study guides and more.", style = MaterialTheme.typography.bodySmall, color = Muted)
                            }
                            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = Gold)
                        }
                    }
                    SectionTitle("Your learning space")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        HomeTile("Modules", "Browse & study", "▦", ::openDriveModules, Modifier.weight(1f), Navy)
                        HomeTile("Favorites", "Your saved picks", "★", ::openFavorites, Modifier.weight(1f), NavySecondary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        HomeTile("Downloads", "Offline access", "↓", ::openDownloads, Modifier.weight(1f), NavyElevated)
                        HomeTile("Settings", "Account preferences", "⚙", { go("profile") }, Modifier.weight(1f), NavySecondary)
                    }
                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = PaleGold), border = androidx.compose.foundation.BorderStroke(1.dp, SoftGold.copy(alpha = 0.6f))) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Image(painter = painterResource(R.drawable.ic_symbol_badge), contentDescription = null, modifier = Modifier.size(44.dp))
                            Column {
                                Text("Keep going. You're doing great!", color = Navy, fontWeight = FontWeight.Bold)
                                Text("Your study resources are ready when you are.", color = Muted, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        SectionTitle("Recent modules")
                        TextButton(onClick = ::openDriveModules) { Text("View all", color = AccentText) }
                    }
                    if (recentDriveModules.isEmpty()) {
                        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
                            Text("Your available module folders will appear here.", modifier = Modifier.padding(16.dp), color = Muted, style = MaterialTheme.typography.bodySmall)
                        }
                    } else recentDriveModules.take(5).forEach { folder ->
                        HubCard(folder.name, if (folder.modifiedAt.isNotBlank()) "Recently updated · ${folder.modifiedAt.take(10)}" else "Recently added to the study library", "Browse materials") { openDriveModule(folder) }
                    }
                    CommunityCard(onClick = { go("reviews") })
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        HomeTile("Request a module", "Missing study material?", "▦", ::openModuleRequest, Modifier.weight(1f), Navy)
                        HomeTile("Contact support", "Get assistance", "●", ::openContactPage, Modifier.weight(1f), NavySecondary)
                    }
                    HomeTile("Student videos", "Lessons from PerfectZA", "▶", ::openYoutubeHub, Modifier.fillMaxWidth(), NavyElevated)
                    if (!demo && profile?.role == "admin") HubCard("Administrator tools", "Manage catalogue records, Telegram collection and study resources.", "Open admin dashboard", { go("admin") })
                }
                "moduleRequest" -> {
                    PageHeader("Request a module", "Tell us which module or study materials are missing.")
                    if (demo) Notice("Sample mode cannot submit requests. Sign in to send a real request.", true)
                    OutlinedTextField(value=requestModuleCode, onValueChange={ requestModuleCode=it }, label={ Text("Module code (required)") }, modifier=Modifier.fillMaxWidth(), singleLine=true, enabled=!busy)
                    OutlinedTextField(value=requestModuleName, onValueChange={ requestModuleName=it }, label={ Text("Module name (required)") }, modifier=Modifier.fillMaxWidth(), singleLine=true, enabled=!busy)
                    OutlinedTextField(value=requestQualification, onValueChange={ requestQualification=it }, label={ Text("Qualification / university (optional)") }, modifier=Modifier.fillMaxWidth(), enabled=!busy)
                    OutlinedTextField(value=requestNotes, onValueChange={ requestNotes=it }, label={ Text("Additional details (optional)") }, modifier=Modifier.fillMaxWidth(), enabled=!busy, minLines=3)
                    Text("Your request is recorded in the app. Your email app will also open with the request details ready to send to the administrator.", color=Muted, style=MaterialTheme.typography.bodySmall)
                    Button(enabled=!busy && !demo && profile!=null, onClick=::sendModuleRequest, modifier=Modifier.fillMaxWidth()) { Text("Submit module request") }
                    OutlinedButton(onClick={ go("home") }, modifier=Modifier.fillMaxWidth()) { Text("Back to dashboard") }
                }
                "contact" -> {
                    PageHeader("Contact & support", "Need help, found a problem or missing study materials? Contact the administrator.")
                    Card(modifier=Modifier.fillMaxWidth(), shape=RoundedCornerShape(18.dp), colors=CardDefaults.cardColors(containerColor=Color.White)) {
                        Column(Modifier.padding(16.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
                            Text("WhatsApp support", color=Navy, style=MaterialTheme.typography.titleMedium, fontWeight=FontWeight.Bold)
                            Text("Chat directly for support or questions.", color=Muted)
                            Button(onClick={ openExternalLink("https://wa.me/27738222664") }, modifier=Modifier.fillMaxWidth()) { Text("Open WhatsApp") }
                        }
                    }
                    Card(modifier=Modifier.fillMaxWidth(), shape=RoundedCornerShape(18.dp), colors=CardDefaults.cardColors(containerColor=Color.White)) {
                        Column(Modifier.padding(16.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
                            Text("Email support", color=Navy, style=MaterialTheme.typography.titleMedium, fontWeight=FontWeight.Bold)
                            Button(onClick={ openExternalLink("mailto:msanindumiso@gmail.com") }, modifier=Modifier.fillMaxWidth()) { Text("Send email") }
                        }
                    }
                    Card(modifier=Modifier.fillMaxWidth(), shape=RoundedCornerShape(18.dp), colors=CardDefaults.cardColors(containerColor=Color.White)) {
                        Column(Modifier.padding(16.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
                            Text("Telegram support", color=Navy, style=MaterialTheme.typography.titleMedium, fontWeight=FontWeight.Bold)
                            Button(onClick={ openExternalLink("https://t.me/ndumisomsani") }, modifier=Modifier.fillMaxWidth()) { Text("Open Telegram") }
                        }
                    }
                    OutlinedButton(onClick={ go("home") }, modifier=Modifier.fillMaxWidth()) { Text("Back to dashboard") }
                }
                "youtube" -> {
                    YoutubeHubScreen(featuredVideoUrl = featuredYoutubeUrl, onOpenChannel = { openExternalLink("https://youtube.com/@perfectza") })
                }
                "favorites" -> {
                    PageHeader("Favorites", "Your saved module folders for quick access.")
                    val savedFolders = driveModules.filter { it.id in favoriteDriveIds }
                    if (savedFolders.isEmpty()) Text("No favourites yet. Open Study modules and tap the star beside a folder to save it.", color=Muted)
                    savedFolders.forEach { folder ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            HubCard(folder.name, "Saved module folder", "Open study materials", { openDriveModule(folder) }, Modifier.weight(1f))
                            TextButton(onClick={ toggleFavorite(folder) }) { Text("★", color=Gold, style=MaterialTheme.typography.titleLarge) }
                        }
                    }
                    OutlinedButton(onClick=::openDriveModules, modifier=Modifier.fillMaxWidth()) { Text("Browse all modules") }
                }
                "driveModules" -> {
                    PageHeader("Study modules", "Explore learning materials organised by module.")
                    CategoryImageRow()
                    OutlinedTextField(value=catalogueSearch, onValueChange={ catalogueSearch=it }, label={ Text("Search module code or folder name") }, modifier=Modifier.fillMaxWidth(), singleLine=true)
                    if (!busy && driveModules.isEmpty()) Text("No modules are available yet. Please check back later.")
                    driveModules.filter { it.name.contains(catalogueSearch, true) }.forEach { folder ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            HubCard(folder.name, "Study module", "Open study materials", { openDriveModule(folder) }, Modifier.weight(1f))
                            TextButton(onClick={ toggleFavorite(folder) }) { Text(if (folder.id in favoriteDriveIds) "★" else "☆", color=Gold, style=MaterialTheme.typography.titleLarge) }
                        }
                    }
                    OutlinedButton(onClick={ openDriveModules() }, enabled=!busy) { Text("Refresh module folders") }
                }
                "driveModuleDetail" -> {
                    PageHeader(driveCurrentFolder?.name ?: selectedDriveModule?.name ?: "Module materials", "Browse folders and study documents in this module.")
                    if (driveFolderTrail.size > 1) {
                        Text("Folder path: " + driveFolderTrail.joinToString("  ›  ") { it.name }, color = Muted, style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(onClick = ::backDriveFolder, enabled = !busy) { Text("← Parent folder") }
                    }
                    if (driveSubfolders.isNotEmpty()) {
                        Text("FOLDERS", color = Blue, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        driveSubfolders.forEach { folder ->
                            HubCard(folder.name, "Subfolder · Open to browse its files", "Open folder") { openDriveSubfolder(folder) }
                        }
                    }
                    OutlinedTextField(value=catalogueSearch, onValueChange={ catalogueSearch=it }, label={ Text("Search documents") }, modifier=Modifier.fillMaxWidth(), singleLine=true)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp), verticalAlignment=Alignment.CenterVertically) {
                        Text("Display", color=Muted, style=MaterialTheme.typography.labelLarge)
                        FilterChip(selected=driveDisplayMode=="grid", onClick={ driveDisplayMode="grid" }, label={ Text("Thumbnails") })
                        FilterChip(selected=driveDisplayMode=="list", onClick={ driveDisplayMode="list" }, label={ Text("List") })
                    }
                    val visiblePdfs = drivePdfs.filter { cleanDrivePdfTitle(it.name, selectedDriveModule?.name.orEmpty()).contains(catalogueSearch, true) || it.name.contains(catalogueSearch, true) }
                    val currentPdfPage = drivePdfPage.coerceIn(0, (visiblePdfs.size - 1).coerceAtLeast(0) / 8)
                    val pagePdfs = visiblePdfs.drop(currentPdfPage * 8).take(8)
                    if (!busy && visiblePdfs.isEmpty()) Text(if (catalogueSearch.isBlank()) "No PDF documents are in this folder yet." else "No documents match your search.")
                    if (driveDisplayMode == "grid") {
                        pagePdfs.chunked(2).forEach { pair ->
                            Row(horizontalArrangement=Arrangement.spacedBy(12.dp), modifier=Modifier.fillMaxWidth()) {
                                pair.forEach { pdf ->
                                    Card(modifier=Modifier.weight(1f), shape=RoundedCornerShape(18.dp), elevation=CardDefaults.cardElevation(defaultElevation=3.dp), colors=CardDefaults.cardColors(containerColor=Color.White)) {
                                        Column(Modifier.padding(10.dp), verticalArrangement=Arrangement.spacedBy(7.dp)) {
                                            DrivePdfPreviewThumbnail(pdf, driveCurrentFolder?.id ?: selectedDriveModule?.id.orEmpty(), backend, Modifier.fillMaxWidth().height(150.dp), onClick={ selectedPreviewPdf=pdf; go("pdfPreview") })
                                            Text("Tap thumbnail to preview first 3 pages", style=MaterialTheme.typography.labelSmall, color=Teal)
                                            Text(cleanDrivePdfTitle(pdf.name, selectedDriveModule?.name.orEmpty()), style=MaterialTheme.typography.titleSmall, color=Navy, maxLines=2)
                                            Text(drivePdfCategory(pdf.name), style=MaterialTheme.typography.labelSmall, color=Blue)
                                            FileDownloadStatus(pdf.sizeBytes, downloadProgress[pdf.id], pdf.id in activeDownloadIds)
                                            Button(enabled=!busy && !demo && selectedDriveModule != null && pdf.id !in activeDownloadIds, onClick={ downloadAndOpenDrivePdf(pdf) }, modifier=Modifier.fillMaxWidth()) {
                                                Text(if (pdf.id in activeDownloadIds) "Downloading…" else "Download & Open")
                                            }
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    } else {
                        pagePdfs.forEach { pdf ->
                            Card(modifier=Modifier.fillMaxWidth(), shape=RoundedCornerShape(18.dp), elevation=CardDefaults.cardElevation(defaultElevation=2.dp), colors=CardDefaults.cardColors(containerColor=Color.White)) {
                                Row(Modifier.padding(12.dp), horizontalArrangement=Arrangement.spacedBy(12.dp), verticalAlignment=Alignment.CenterVertically) {
                                    DrivePdfPreviewThumbnail(pdf, selectedDriveModule?.id.orEmpty(), backend, Modifier.width(88.dp).height(112.dp), onClick={ selectedPreviewPdf=pdf; go("pdfPreview") })
                                    Text("Preview 3 pages", style=MaterialTheme.typography.labelSmall, color=Teal)
                                    Column(Modifier.weight(1f), verticalArrangement=Arrangement.spacedBy(5.dp)) {
                                        Text(cleanDrivePdfTitle(pdf.name, selectedDriveModule?.name.orEmpty()), style=MaterialTheme.typography.titleSmall, color=Navy)
                                        Text(drivePdfCategory(pdf.name), style=MaterialTheme.typography.labelSmall, color=Blue)
                                        Text("Original: ${pdf.name}", style=MaterialTheme.typography.bodySmall, color=Muted, maxLines=2)
                                        FileDownloadStatus(pdf.sizeBytes, downloadProgress[pdf.id], pdf.id in activeDownloadIds)
                                        Button(enabled=!busy && !demo && selectedDriveModule != null && pdf.id !in activeDownloadIds, onClick={ downloadAndOpenDrivePdf(pdf) }) {
                                            Text(if (pdf.id in activeDownloadIds) "Downloading…" else "Download & Open")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (visiblePdfs.size > 8) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.SpaceBetween, verticalAlignment=Alignment.CenterVertically) {
                            TextButton(enabled=currentPdfPage > 0, onClick={ drivePdfPage=(currentPdfPage-1).coerceAtLeast(0) }) { Text("Previous") }
                            Text("Page ${currentPdfPage+1} of ${(visiblePdfs.size+7)/8}", color=Muted, style=MaterialTheme.typography.labelMedium)
                            TextButton(enabled=(currentPdfPage+1)*8 < visiblePdfs.size, onClick={ drivePdfPage=currentPdfPage+1 }) { Text("Next") }
                        }
                    }
                    OutlinedButton(onClick={ openDriveModules() }) { Text("Back to modules") }
                }
                "pdfPreview" -> {
                    val previewPdf = selectedPreviewPdf
                    if (previewPdf != null && selectedDriveModule != null) {
                        DrivePdfPreviewScreen(
                            pdf = previewPdf,
                            folderId = (driveCurrentFolder ?: selectedDriveModule)!!.id,
                            backend = backend,
                            onBack = { go("driveModuleDetail") },
                            onDownload = { go("driveModuleDetail"); downloadAndOpenDrivePdf(previewPdf) }
                        )
                    } else {
                        PageHeader("Preview unavailable", "Return to the module and select a document again.")
                        OutlinedButton(onClick={ go("driveModuleDetail") }) { Text("Back to materials") }
                    }
                }
                "colleges" -> {
                    PageHeader("UNISA colleges", "Choose a college to browse its qualifications.")
                    OutlinedTextField(value=catalogueSearch, onValueChange={ catalogueSearch=it }, label={ Text("Search colleges") }, modifier=Modifier.fillMaxWidth(), singleLine=true)
                    val visibleColleges = colleges.filter { it.name.contains(catalogueSearch, ignoreCase=true) || it.id.contains(catalogueSearch, ignoreCase=true) }
                    if (!busy && visibleColleges.isEmpty()) Text("No colleges found.")
                    visibleColleges.forEach { college -> HubCard(college.name, "Browse qualifications offered by this college.", "View qualifications") { openCollege(college) } }
                    OutlinedButton(onClick = { go("home") }) { Text("Back to dashboard") }
                }
                "qualifications" -> {
                    PageHeader(selectedCollege?.name ?: "Qualifications", "Select a qualification to view its modules.")
                    OutlinedTextField(value=catalogueSearch, onValueChange={ catalogueSearch=it }, label={ Text("Search qualifications or code") }, modifier=Modifier.fillMaxWidth(), singleLine=true)
                    val visibleQualifications = qualifications.filter { it.title.contains(catalogueSearch, ignoreCase=true) || it.qualificationCode.contains(catalogueSearch, ignoreCase=true) }
                    if (!busy && visibleQualifications.isEmpty()) Text("No qualifications found for this college.")
                    visibleQualifications.forEach { q ->
                        val details = listOf(q.qualificationCode, q.level, q.academicYear?.let { "Academic year $it" }.orEmpty(), q.description).filter { it.isNotBlank() }.joinToString(" · ")
                        HubCard(q.title + if (!q.published) " · Draft" else "", details, "View modules") { openModules(q) }
                    }
                    OutlinedButton(onClick = { go("colleges") }) { Text("Back to colleges") }
                }
                "modules" -> {
                    PageHeader(qualification?.title ?: "Modules", "Modules in this qualification")
                    if (!busy && modules.isEmpty()) Text("No modules are available yet.")
                    OutlinedTextField(value=catalogueSearch, onValueChange={ catalogueSearch=it }, label={ Text("Search modules or module code") }, modifier=Modifier.fillMaxWidth(), singleLine=true)
                    modules.filter { it.title.contains(catalogueSearch, ignoreCase=true) || it.code.contains(catalogueSearch, ignoreCase=true) }.forEach { m -> HubCard(m.title + if (!m.published) " · Draft" else "", listOf(m.code, m.credits?.let { "$it credits" }.orEmpty(), m.nqfLevel?.let { "NQF $it" }.orEmpty(), m.semester.takeIf { it.isNotBlank() }?.let { "Semester $it" }.orEmpty(), m.academicYear?.let { "Academic year $it" }.orEmpty(), m.description).filter { it.isNotBlank() }.joinToString(" · "), "View module") { selectedModule = m; go("moduleDetail"); documents = emptyList(); if (!demo) run { documents = backend.documents(m.id) } } }
                    OutlinedButton(onClick = { go("qualifications") }) { Text("Back to qualifications") }
                }
                "moduleDetail" -> {
                    PageHeader(selectedModule?.title ?: "Module", selectedModule?.code.orEmpty())
                    Text(selectedModule?.description.orEmpty())
                    Text("Published documents", style = MaterialTheme.typography.titleLarge)
                    if (!busy && documents.isEmpty()) Text("No documents are available yet.")
                    MaterialCategories.forEach { category ->
                        val items = documents.filter { it.category == category }
                        if (items.isNotEmpty()) {
                            CategoryHeader(category)
                            items.forEach { doc -> Card(modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) { Text(doc.title, style=MaterialTheme.typography.titleMedium); val academicDetails = listOf(doc.academicYear?.let { "Academic year $it" }.orEmpty(), doc.semester.takeIf { it.isNotBlank() }?.let { "Semester $it" }.orEmpty()).filter { it.isNotBlank() }.joinToString(" · "); if (academicDetails.isNotBlank()) Text(academicDetails, style=MaterialTheme.typography.bodySmall, color=Color.Gray); if (doc.description.isNotBlank()) Text(doc.description); FileDownloadStatus("", downloadProgress[doc.id], doc.id in activeDownloadIds); Button(enabled=!busy && !demo && doc.id !in activeDownloadIds, onClick={ downloadAndOpenDocument(doc) }) { Text(if (doc.id in activeDownloadIds) "Downloading…" else "Download & Open PDF") } } } }
                        }
                    }
                    OutlinedButton(onClick = { go("modules") }) { Text("Back to modules") }
                }
                "search" -> {
                    PageHeader("Search the catalogue", "Search colleges, qualifications and module codes in one place.")
                    CategoryImageRow()
                    OutlinedTextField(value = searchQuery, onValueChange = { searchQuery = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text("What are you looking for?") }, leadingIcon = { Text("⌕", style = MaterialTheme.typography.titleLarge, color = Blue) })
                    if (busy && searchColleges.isEmpty()) Text("Loading catalogue...")
                    if (searchQuery.isBlank()) Text("Start typing a college, qualification name or module code.", color = Muted)
                    else {
                        val term = searchQuery.trim()
                        val foundColleges = searchColleges.filter { it.name.contains(term, true) || it.id.contains(term, true) }
                        val foundQualifications = searchQualifications.filter { it.title.contains(term, true) || it.qualificationCode.contains(term, true) }
                        val foundModules = searchModules.filter { it.title.contains(term, true) || it.code.contains(term, true) }.take(30)
                        if (foundColleges.isEmpty() && foundQualifications.isEmpty() && foundModules.isEmpty() && !busy) Text("No matches found. Try a different name or module code.")
                        if (foundColleges.isNotEmpty()) {
                            Text("COLLEGES", color = Blue, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            foundColleges.forEach { c -> HubCard(c.name, "Browse qualifications in this college.", "View college") { openCollege(c) } }
                        }
                        if (foundQualifications.isNotEmpty()) {
                            Text("QUALIFICATIONS", color = Blue, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            foundQualifications.take(25).forEach { qf -> HubCard(qf.title, listOf(qf.qualificationCode, qf.level, qf.academicYear?.toString().orEmpty()).filter { it.isNotBlank() }.joinToString(" · "), "View modules") { openModules(qf) } }
                        }
                        if (foundModules.isNotEmpty()) {
                            Text("MODULES", color = Blue, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            foundModules.forEach { mod ->
                                val parent = searchQualifications.firstOrNull { it.id == mod.qualificationId }
                                HubCard(mod.title, listOf(mod.code, parent?.title.orEmpty()).filter { it.isNotBlank() }.joinToString(" · "), "Open module") {
                                    if (parent != null) {
                                        qualification = parent; selectedModule = mod; go("moduleDetail"); documents = emptyList()
                                        if (!demo) run { documents = backend.documents(mod.id) }
                                    }
                                }
                            }
                        }
                    }
                }
                "downloads" -> {
                    PageHeader("My files", "PDFs recently opened from your study materials.")
                    if (localDownloads.isEmpty()) {
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
                            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Image(painter = painterResource(R.drawable.ic_symbol_document), contentDescription = null, modifier = Modifier.size(52.dp))
                                Text("No recent PDFs", style = MaterialTheme.typography.titleMedium, color = Navy, fontWeight = FontWeight.Bold)
                                Text("When you open a study document, it will appear here while it remains in temporary app storage.", color = Muted)
                            }
                        }
                    } else localDownloads.forEach { file ->
                        HubCard(file.name, "PDF · Recently opened", "Open PDF") {
                            val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
                            context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                        }
                    }
                    Text("These are temporary cached files, not permanent offline downloads.", color = Muted, style = MaterialTheme.typography.bodySmall)
                }
                "profile" -> {
                    PageHeader("My profile", "Manage your Student Module Hub account.")
                    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Image(
                                painter = painterResource(R.drawable.avatar_student),
                                contentDescription = "Default student profile avatar",
                                modifier = Modifier.size(92.dp).clip(CircleShape).border(3.dp, Gold, CircleShape),
                                contentScale = ContentScale.Crop
                            )
                            Text(if (demo) "Sample student" else profile?.name.orEmpty().ifBlank { "Student" }, style = MaterialTheme.typography.titleLarge, color = Navy, fontWeight = FontWeight.Bold)
                            Text(if (demo) "Sample profile · not signed in" else profile?.email.orEmpty(), color = Muted)
                            Surface(color = Color(0xFFFFF3CF), shape = RoundedCornerShape(50)) {
                                Text(if (demo) "SAMPLE ACCOUNT" else (profile?.role ?: "STUDENT").uppercase(), color = Color(0xFF805600), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
                            }
                        }
                    }
                    Text("ACCOUNT", color = Blue, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    HubCard("My qualifications", "Browse qualifications and their modules.", "Browse catalogue", ::openQualifications)
                    HubCard("My recent files", "View PDFs opened from study materials.", "View files", ::openDownloads)
                    if (!demo && profile?.role == "admin") HubCard("Administrator tools", "Manage catalogue records and study resources.", "Open admin", { go("admin") })
                    Text("Account email", color = Muted, style = MaterialTheme.typography.labelSmall)
                    Text(if (demo) "Not signed in" else profile?.email.orEmpty(), color = Navy)
                    TextButton(enabled = !busy, onClick = { if (demo) { demo = false; profile = null; go("welcome") } else run { backend.logout(); profile = null; screen = "welcome" } }) { Text("Sign out") }
                }
                "reviews" -> {
                    val currentProfile = profile
                    if (currentProfile != null && !demo) StudentReviewsScreen(backend, currentProfile) { go("home") }
                    else {
                        PageHeader("Student reviews", "Sign in to submit feedback and read approved reviews.")
                        OutlinedButton(onClick = { go("login") }) { Text("Sign in") }
                    }
                }
                "admin" -> if (!demo && profile?.role == "admin") { AdminPanel(backend) { go("home") } } else { Text("Administrator access required.") }
            }
            Spacer(Modifier.height(12.dp))
            Text("© 2026 Student Module Hub · Version ${BuildConfig.VERSION_NAME}", color = if (screen in photoScreens) Color.White.copy(alpha = 0.72f) else Muted, style = MaterialTheme.typography.labelSmall)
            Text("Independent student-support resource. Not affiliated with UNISA.", color = if (screen in photoScreens) Color.White.copy(alpha = 0.72f) else Muted, style = MaterialTheme.typography.labelSmall)
            Text("Learn • Access • Succeed", color = if (screen in photoScreens) SoftGold else AccentText, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
        }
        }
    }
}

@Composable
private fun FileDownloadStatus(sizeBytes: String, progress: Pair<Long, Long>?, active: Boolean) {
    val size = sizeBytes.toLongOrNull()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(color = Color(0xFFEAF0FF), shape = RoundedCornerShape(7.dp)) {
            Text("PDF", modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp), color = Blue, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
        Text(if (size != null && size > 0L) formatFileSize(size) else "PDF document", color = Muted, style = MaterialTheme.typography.labelSmall)
    }
    if (progress != null) {
        val received = progress.first.coerceAtLeast(0L)
        val total = progress.second
        val percent = if (total > 0L) ((received * 100L) / total).toInt().coerceIn(0, 100) else 0
        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (active) "Downloading" else "Downloaded", color = if (active) Blue else Color(0xFF16845B), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                Text(if (total > 0L) "$percent%" else formatFileSize(received), color = Navy, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
            if (total > 0L) {
                LinearProgressIndicator(progress = percent / 100f, modifier = Modifier.fillMaxWidth(), color = Blue, trackColor = Color(0xFFE3EAF5))
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Blue, trackColor = Color(0xFFE3EAF5))
            }
        }
    }
}
private fun formatFileSize(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> String.format(java.util.Locale.ROOT, "%.0f KB", bytes / 1024.0)
    bytes < 1024L * 1024L * 1024L -> String.format(java.util.Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0))
    else -> String.format(java.util.Locale.ROOT, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
}

private fun cleanDrivePdfTitle(fileName: String, moduleName: String): String {
    var title = fileName.substringBeforeLast('.', fileName)
    if (moduleName.isNotBlank()) title = title.replace(Regex("^\\s*${Regex.escape(moduleName)}[ _.-]*", RegexOption.IGNORE_CASE), "")
    title = title.replace(Regex("(?i)\\b(TL|TUT(?:ORIAL)?[ _-]*LETTER)[ _-]*0*(\\d+)\\b"), "Tutorial Letter $2")
        .replace(Regex("(?i)\\b(SG|STUDY[ _-]*GUIDE)\\b"), "Study Guide")
        .replace(Regex("(?i)\\b(ASSIGNMENT|ASSIGN|A)[ _-]*0*(\\d+)\\b"), "Assignment $2")
        .replace(Regex("(?i)\\b(POE|PORTFOLIO[ _-]*OF[ _-]*EVIDENCE)\\b"), "Portfolio of Evidence")
        .replace(Regex("(?i)\\b(EXAM|EXAMINATION)[ _-]*(PAPER)?\\b"), "Examination Paper")
        .replace(Regex("(?i)\\b(FINAL|UPDATED|COPY|VERSION|V)\\b"), " ")
        .replace(Regex("[_\\-.]+"), " ")
        .replace(Regex("\\s+"), " ").trim()
    return title.ifBlank { fileName }
}
private fun drivePdfCategory(fileName: String): String {
    val name = fileName.lowercase()
    return when {
        Regex("\\b(tl|tutorial|tut)[ _-]*letter\\b|\\btl[ _-]*0*\\d+").containsMatchIn(name) -> "Tutorial letter"
        ("study" in name && "guide" in name) || Regex("\\bsg\\b").containsMatchIn(name) -> "Study guide"
        "textbook" in name || "prescribed book" in name || "course reader" in name -> "Textbook"
        "memorandum" in name || "memoranda" in name || Regex("\\bmemo\\b").containsMatchIn(name) -> "Memorandum"
        "question paper" in name || "past paper" in name || "previous paper" in name -> "Previous question paper"
        "assign" in name || Regex("\\ba[ _-]*0*\\d+\\b").containsMatchIn(name) -> "Assignment"
        "exam" in name || "examination" in name -> "Examination"
        "poe" in name || "portfolio" in name -> "Portfolio"
        else -> "Study material"
    }
}
@Composable
private fun DrivePdfPreviewThumbnail(pdf: DriveFolderPdf, folderId: String, backend: Backend, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val context = LocalContext.current
    val preview by produceState<Bitmap?>(initialValue = null, key1 = pdf.id, key2 = folderId) {
        value = withContext(Dispatchers.IO) {
            try {
                val cache = File(context.cacheDir, "pdf-previews").apply { mkdirs() }
                val safeId = pdf.id.hashCode().toUInt().toString()
                val file = File(cache, "$safeId.jpg")
                if (!file.exists() || file.length() == 0L) backend.downloadDrivePdfThumbnail(pdf.id, folderId, file)
                android.graphics.BitmapFactory.decodeFile(file.absolutePath)
            } catch (_: Exception) { null }
        }
    }
    if (preview != null) {
        Image(bitmap=preview!!.asImageBitmap(), contentDescription="Open three-page preview of ${cleanDrivePdfTitle(pdf.name, "")}", modifier=modifier.clickable(onClick=onClick), contentScale=ContentScale.Fit)
    } else {
        Box(modifier.background(Color(0xFFE8EEF8), RoundedCornerShape(10.dp)).clickable(onClick=onClick), contentAlignment=Alignment.Center) {
            Column(horizontalAlignment=Alignment.CenterHorizontally, verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Text("PDF", color=Blue, fontWeight=FontWeight.Bold)
                Text("Preview", color=Muted, style=MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable fun Brand(onDark: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Image(
            painter = painterResource(R.mipmap.ic_hub),
            contentDescription = "Student Module Hub app icon",
            modifier = Modifier.size(54.dp).clip(RoundedCornerShape(16.dp)).border(1.dp, Gold.copy(alpha = 0.75f), RoundedCornerShape(16.dp)),
            contentScale = ContentScale.Crop
        )
        Column {
            Text("STUDENT", fontWeight = FontWeight.Bold, color = if (onDark) Color.White else Navy, style = MaterialTheme.typography.labelLarge)
            Text("MODULE HUB", fontWeight = FontWeight.ExtraBold, color = Gold, style = MaterialTheme.typography.titleMedium)
            Text("Learn • Access • Succeed", style = MaterialTheme.typography.bodySmall, color = if (onDark) SoftGold else Muted)
        }
    }
}

@Composable fun GoldDivider(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.decor_divider),
        contentDescription = null,
        modifier = modifier.width(132.dp).height(26.dp),
        contentScale = ContentScale.Fit
    )
}

@Composable fun Notice(text: String, error: Boolean) {
    Surface(
        color = if (error) Color(0xFFFFF1E8) else PaleGold,
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (error) Color(0xFFF0C8AE) else SoftGold.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(text, modifier = Modifier.padding(14.dp), color = if (error) Color(0xFF7A3B1E) else Navy, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable fun PageHeader(title: String, subtitle: String, onDark: Boolean = false) {
    Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = if (onDark) Color.White else Navy)
    if (subtitle.isNotBlank()) Text(subtitle, color = if (onDark) SoftGold else Muted)
}

@Composable fun SectionTitle(title: String, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.width(4.dp).height(16.dp).background(Gold, RoundedCornerShape(2.dp)))
        Text(title.uppercase(), color = AccentText, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable fun CategoryImageRow() {
    val categories = listOf(
        "Study Materials" to R.drawable.category_study_materials,
        "Assignments" to R.drawable.category_assignments,
        "Research" to R.drawable.category_research,
        "Past Papers" to R.drawable.category_past_papers
    )
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        categories.forEach { (title, image) ->
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp), modifier = Modifier.width(138.dp)) {
                Column {
                    Image(painter = painterResource(image), contentDescription = "$title academic collection", modifier = Modifier.fillMaxWidth().height(100.dp), contentScale = ContentScale.Crop)
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(title, style = MaterialTheme.typography.titleSmall, color = Navy, fontWeight = FontWeight.Bold)
                        Text("Academic collection", style = MaterialTheme.typography.labelSmall, color = Muted)
                    }
                }
            }
        }
    }
}

@Composable fun CategoryHeader(category: String) {
    val image = when (category) {
        "Assignment Questions" -> R.drawable.category_assignments
        "Examination Question Papers", "Examination Memorandums" -> R.drawable.category_past_papers
        else -> R.drawable.category_study_materials
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Image(painter = painterResource(image), contentDescription = null, modifier = Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)), contentScale = ContentScale.Crop)
        Column(Modifier.weight(1f)) {
            Text(category, style = MaterialTheme.typography.titleMedium, color = Navy, fontWeight = FontWeight.Bold)
            Text("Curated study resources", style = MaterialTheme.typography.bodySmall, color = Muted)
        }
    }
}

@Composable fun CommunityCard(onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)) {
        Box(Modifier.fillMaxWidth().height(168.dp)) {
            Image(painter = painterResource(R.drawable.student_community), contentDescription = "Diverse students studying together", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Navy.copy(alpha = 0.12f), Navy.copy(alpha = 0.9f)))))
            Column(Modifier.align(Alignment.BottomStart).padding(18.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("STUDENT COMMUNITY", color = SoftGold, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
                Text("Student reviews", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Read and submit feedback from fellow students", color = Color.White.copy(alpha = 0.88f), style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = Gold, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 16.dp))
        }
    }
}

@Composable fun HubCard(title: String, body: String, action: String, onClick: () -> Unit) {
    HubCard(title, body, action, onClick, Modifier)
}

@Composable fun HubCard(title: String, body: String, action: String, onClick: () -> Unit, modifier: Modifier) {
    Card(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Hairline),
        colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(48.dp).background(PaleGold, RoundedCornerShape(15.dp)), contentAlignment = Alignment.Center) {
                Image(painter = painterResource(R.drawable.ic_symbol_book), contentDescription = null, modifier = Modifier.size(30.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Navy)
                if (body.isNotBlank()) Text(body, style = MaterialTheme.typography.bodyMedium, color = Muted)
                Text(action, color = AccentText, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = Gold)
        }
    }
}

@Composable fun HomeTile(title: String, subtitle: String, symbol: String, onClick: () -> Unit, modifier: Modifier = Modifier, tileColor: Color = Navy) {
    val contentColor = if (tileColor.luminance() > 0.55f) Navy else Color.White
    val subColor = if (contentColor == Navy) Navy.copy(alpha = 0.72f) else SoftGold
    Card(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(20.dp), elevation = CardDefaults.cardElevation(defaultElevation = 3.dp), colors = CardDefaults.cardColors(containerColor = tileColor)) {
        Column(Modifier.fillMaxWidth().heightIn(min=116.dp).padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Box(Modifier.size(38.dp).background(if (contentColor == Navy) Navy.copy(alpha = 0.1f) else Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                val tileIcon = when (symbol) {
                    "▦" -> Icons.Filled.School
                    "●" -> Icons.Filled.Person
                    "↓" -> Icons.Filled.Download
                    else -> Icons.Filled.Search
                }
                if (symbol == "★" || symbol == "⚙" || symbol == "▶") Text(symbol, color = if (contentColor == Navy) Navy else Gold, style = MaterialTheme.typography.titleLarge)
                else Icon(tileIcon, contentDescription = null, tint = if (contentColor == Navy) Navy else Gold, modifier = Modifier.size(25.dp))
            }
            Text(title, color = contentColor, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, color = subColor, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable fun AuthScreen(title: String, subtitle: String, action: String, busy: Boolean, register: Boolean, onBack: () -> Unit, onSubmit: (String, String, String) -> Unit, onGoogle: () -> Unit, onSecondary: () -> Unit, secondary: String) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmVisible by remember { mutableStateOf(false) }
    var validation by remember { mutableStateOf("") }

    TextButton(onClick = onBack, enabled = !busy, colors = ButtonDefaults.textButtonColors(contentColor = SoftGold)) { Text("← Back") }
    Brand(onDark = true)
    Spacer(Modifier.height(2.dp))
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp), colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.97f)), elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PageHeader(title, subtitle)
            if (validation.isNotBlank()) Notice(validation, true)

            if (register) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; validation = "" },
                    label = { Text("Full name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = !busy
                )
            }
            OutlinedTextField(
                value = email,
                onValueChange = { email = it; validation = "" },
                label = { Text("Email address") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !busy,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it; validation = "" },
                label = { Text(if (register) "Create password" else "Password") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !busy,
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    TextButton(onClick = { passwordVisible = !passwordVisible }, enabled = !busy) {
                        Text(if (passwordVisible) "Hide" else "Show")
                    }
                }
            )
            if (register) {
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it; validation = "" },
                    label = { Text("Confirm password") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = !busy,
                    visualTransformation = if (confirmVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        TextButton(onClick = { confirmVisible = !confirmVisible }, enabled = !busy) {
                            Text(if (confirmVisible) "Hide" else "Show")
                        }
                    }
                )
            }
            Button(enabled = !busy, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Navy, contentColor = Color.White), onClick = {
                validation = Validation.auth(name, email, password, register, confirmPassword)
                if (validation.isEmpty()) onSubmit(name.trim(), email.trim(), password)
            }) { Text(action, fontWeight = FontWeight.Bold) }
            Text("OR", modifier = Modifier.fillMaxWidth(), color = Muted, style = MaterialTheme.typography.labelMedium)
            OutlinedButton(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = onGoogle) { Text("Continue with Google") }
            TextButton(enabled = !busy, onClick = onSecondary, modifier = Modifier.fillMaxWidth()) { Text(secondary, color = AccentText) }
        }
    }
}

@Composable fun ForgotScreen(busy: Boolean, onBack: () -> Unit, onSubmit: (String) -> Unit) {
    var email by remember { mutableStateOf("") }; var validation by remember { mutableStateOf("") }
    TextButton(onClick = onBack, enabled = !busy, colors = ButtonDefaults.textButtonColors(contentColor = SoftGold)) { Text("← Back") }
    Brand(onDark = true)
    Spacer(Modifier.height(2.dp))
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp), colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.97f)), elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PageHeader("Forgot password?", "Enter your email to request recovery instructions.")
            if (validation.isNotEmpty()) Notice(validation, true)
            OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email address") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
            Button(enabled = !busy, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Navy, contentColor = Color.White), onClick = { if (!Validation.email(email)) validation = "Enter a valid email address." else { validation = ""; onSubmit(email.trim()) } }) { Text("Send recovery email", fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable fun ResetScreen(busy: Boolean, onSubmit: (String) -> Unit) {
    var pass by remember { mutableStateOf("") }; var confirm by remember { mutableStateOf("") }; var warning by remember { mutableStateOf("") }
    Brand(onDark = true)
    Spacer(Modifier.height(2.dp))
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp), colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.97f)), elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PageHeader("Set a new password", "Choose a password for your account.")
            if (warning.isNotEmpty()) Notice(warning, true)
            OutlinedTextField(value = pass, onValueChange = { pass = it }, label = { Text("New password") }, singleLine = true, modifier = Modifier.fillMaxWidth(), visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
            OutlinedTextField(value = confirm, onValueChange = { confirm = it }, label = { Text("Confirm password") }, singleLine = true, modifier = Modifier.fillMaxWidth(), visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
            Button(enabled = !busy, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Navy, contentColor = Color.White), onClick = { warning = when { pass.length < 8 -> "Use at least 8 characters."; pass != confirm -> "Passwords do not match."; else -> "" }; if (warning.isEmpty()) onSubmit(pass) }) { Text("Update password", fontWeight = FontWeight.Bold) }
        }
    }
}


@Composable
fun StudentReviewsScreen(backend: Backend, profile: Profile, onBack: () -> Unit) {
    var reviews by remember { mutableStateOf<List<StudentReview>>(emptyList()) }
    var rating by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    fun refresh() {
        scope.launch {
            busy = true
            try { reviews = backend.studentReviews() }
            catch (e: Exception) { notice = e.message ?: "Could not load reviews." }
            finally { busy = false }
        }
    }
    LaunchedEffect(profile.id) { refresh() }
    PageHeader("Student reviews", "Share your experience and help improve the Student Module Hub.")
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)) {
        Box(Modifier.fillMaxWidth().height(150.dp)) {
            Image(painter = painterResource(R.drawable.student_community), contentDescription = "Students studying together in a university library", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Navy.copy(alpha = 0.88f)))))
            Text("Real feedback from the student community", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.BottomStart).padding(16.dp))
        }
    }
    if (notice.isNotBlank()) Notice(notice, true)
    if (profile.role != "admin") {
        Text("Your rating", style = MaterialTheme.typography.titleMedium, color = Navy, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..5).forEach { value ->
                TextButton(onClick = { rating = value }, enabled = !busy) {
                    Text(if (value <= rating) "★" else "☆", color = if (value <= rating) Gold else Muted, style = MaterialTheme.typography.headlineSmall)
                }
            }
        }
        OutlinedTextField(value = comment, onValueChange = { comment = it.take(1000) },
            label = { Text("Your review") }, placeholder = { Text("Tell other students what you find useful…") },
            modifier = Modifier.fillMaxWidth(), minLines = 3, enabled = !busy)
        Button(enabled = !busy && comment.trim().length >= 5, modifier = Modifier.fillMaxWidth(), onClick = {
            scope.launch {
                busy = true; notice = ""
                try {
                    backend.submitStudentReview(profile.id, profile.name, rating, comment)
                    comment = ""
                    notice = "Thank you. Your review has been submitted for approval before it appears publicly."
                    reviews = backend.studentReviews()
                } catch (e: Exception) { notice = e.message ?: "Your review could not be submitted." }
                finally { busy = false }
            }
        }) { Text("Submit review") }
    } else {
        Text("Administrator moderation", style = MaterialTheme.typography.titleMedium, color = Navy, fontWeight = FontWeight.Bold)
        Text("Approve genuine student submissions before they appear to everyone.", color = Muted, style = MaterialTheme.typography.bodySmall)
    }
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    val visibleReviews = if (profile.role == "admin") reviews else reviews.filter { it.approved }
    if (visibleReviews.isEmpty() && !busy) Text("No approved student reviews yet. Be the first to share useful feedback.", color = Muted)
    visibleReviews.forEach { review ->
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(review.displayName, color = Navy, fontWeight = FontWeight.Bold)
                    Text("★".repeat(review.rating.coerceIn(1,5)), color = Gold)
                }
                Text(review.comment, color = Navy)
                Text(review.createdAt.take(10), color = Muted, style = MaterialTheme.typography.labelSmall)
                if (profile.role == "admin" && !review.approved) {
                    Text("Awaiting approval", color = Color(0xFF9A6500), style = MaterialTheme.typography.labelSmall)
                    Button(enabled = !busy, onClick = {
                        scope.launch {
                            busy = true
                            try { backend.moderateStudentReview(review.id, true); reviews = backend.studentReviews(); notice = "Review approved." }
                            catch (e: Exception) { notice = e.message ?: "Could not approve review." }
                            finally { busy = false }
                        }
                    }) { Text("Approve review") }
                }
            }
        }
    }
    OutlinedButton(enabled = !busy, onClick = ::refresh, modifier = Modifier.fillMaxWidth()) { Text("Refresh reviews") }
    OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
}
