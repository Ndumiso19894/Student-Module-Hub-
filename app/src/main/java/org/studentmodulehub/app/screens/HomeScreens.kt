package org.studentmodulehub.app

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContactMail
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.PostAdd
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.io.File

/* ------------------------------------------------------------------------- */
/* Home dashboard                                                             */
/* ------------------------------------------------------------------------- */

@Composable
fun HomeScreen(
    profile: Profile?,
    avatarUri: String?,
    totalModuleCount: Int,
    recentFolders: List<DriveModuleFolder>,
    favoriteCount: Int,
    downloadCount: Int,
    onSearch: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenModules: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenServices: () -> Unit,
    lastStudyTitle: String,
    lastStudySubtitle: String,
    onContinueStudy: () -> Unit,
    onOpenFolder: (DriveModuleFolder) -> Unit,
    onOpenReviews: () -> Unit,
    onRequest: () -> Unit,
    onContact: () -> Unit,
    onYoutube: () -> Unit,
    onStudentGuide: () -> Unit,
    onStudyPlanner: () -> Unit,
    onAdmin: () -> Unit
) {
    val firstName = profile?.name?.trim()?.substringBefore(' ')?.ifBlank { "Student" } ?: "Student"
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = Space.gutter, end = Space.gutter, top = Space.md, bottom = Space.xl
        ),
        verticalArrangement = Arrangement.spacedBy(Space.md)
    ) {
        item {
            HubSurface(color = Navy, border = null, radius = Radius.panel) {
                Column(
                    Modifier.fillMaxWidth().padding(Space.lg),
                    verticalArrangement = Arrangement.spacedBy(Space.md)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("SCHOLENTRA  ·  YOUR STUDY SPACE", color = SoftGold, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        HomeProfileAvatar(profile?.name, avatarUri, onOpenProfile)
                    }
                    Text(
                        "Your studies,\nall in one place.",
                        color = Color.White,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Find study modules, learning materials and practical student support in one place.",
                        color = SoftGold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        HubButton(label = "Browse modules", onClick = onOpenModules, fullWidth = false)
                        HubButton(label = "Study planner", onClick = onStudyPlanner, variant = HubButtonVariant.Secondary, fullWidth = false)
                    }
                }
            }
        }
        item {
            HubSurface {
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .clickable(onClickLabel = "Search study materials", onClick = onSearch)
                        .padding(horizontal = Space.lg, vertical = Space.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Space.md)
                ) {
                    Box(
                        Modifier.size(42.dp)
                            .clip(RoundedCornerShape(Radius.small))
                            .background(BlueMist),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = null, tint = Blue)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
                        Text("Find study materials", color = Ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("Search modules, folders and PDFs", color = Muted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                HomeStatTile("Modules", totalModuleCount.toString(), Icons.Filled.MenuBook, Modifier.weight(1f), onOpenModules)
                HomeStatTile("Saved", favoriteCount.toString(), Icons.Filled.Star, Modifier.weight(1f), onOpenFavorites)
                HomeStatTile("Offline", downloadCount.toString(), Icons.Filled.Download, Modifier.weight(1f), onOpenDownloads)
            }
        }
        item {
            HubSurface {
                Column(
                    Modifier.fillMaxWidth().padding(Space.lg),
                    verticalArrangement = Arrangement.spacedBy(Space.sm)
                ) {
                    Text("CONTINUE STUDYING", color = AccentText, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    if (lastStudyTitle.isBlank()) {
                        Text("Choose a document to get started", color = Ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("Your last opened or downloaded PDF will appear here.", color = Muted, style = MaterialTheme.typography.bodySmall)
                        HubButton(label = "Browse modules", onClick = onOpenModules)
                    } else {
                        Text(lastStudyTitle, color = Ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2)
                        Text(lastStudySubtitle, color = Muted, style = MaterialTheme.typography.bodySmall)
                        HubButton(label = "Continue reading", onClick = onContinueStudy, icon = Icons.Filled.MenuBook)
                    }
                }
            }
        }
        item {
            SectionHeader(
                title = "Recent modules",
                subtitle = if (recentFolders.isEmpty()) "Your modules will appear here" else "Recently available study folders",
                actionLabel = "View all",
                onAction = onOpenModules
            )
        }
        if (recentFolders.isEmpty()) {
            item {
                HubStatePanel(
                    kind = HubStateKind.Empty,
                    title = "No modules loaded yet",
                    message = "Browse the study library to view available module folders.",
                    actionLabel = "Browse modules",
                    onAction = onOpenModules,
                    compact = true
                )
            }
        } else {
            items(recentFolders.take(4), key = { it.id }) { folder ->
                ModuleRow(
                    folder = folder,
                    favorite = false,
                    onOpen = { onOpenFolder(folder) },
                    onToggleFavorite = {}
                )
            }
        }
        item {
            SectionHeader("Explore Scholentra", subtitle = "Your learning tools and student support")
            Row(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                QuickTile("Student services", "Support and guidance", Icons.Filled.SupportAgent, Modifier.weight(1f), onOpenServices)
                QuickTile("Search materials", "Find a module or PDF", Icons.Filled.Search, Modifier.weight(1f), onSearch)
            }
        }
        item {
            ServiceTile("Student reviews", "Read and share honest student feedback", Icons.Filled.RateReview, onClick = onOpenReviews)
        }
        item {
            ServiceTile("Request a module", "Tell us what is missing from your studies", Icons.Filled.PostAdd, onClick = onRequest)
        }
        item {
            ServiceTile("Contact & support", "WhatsApp, email and Telegram support", Icons.Filled.ContactMail, onClick = onContact)
        }
        item {
            ServiceTile("Student videos", "Lessons and guidance from PerfectZA", Icons.Filled.OndemandVideo, onClick = onYoutube)
        }
        item {
            ServiceTile("Assignment planner", "Import a myUnisa screenshot and track assignment deadlines", Icons.Filled.PostAdd, onClick = onStudyPlanner)
        }
        item {
            ServiceTile("UNISA Student Guide", "Applications, registration, fees, myUnisa, assignments and exams", Icons.Filled.MenuBook, onClick = onStudentGuide)
        }
        if (profile?.role == "admin") {
            item {
                ServiceTile("Administrator tools", "Manage catalogue records and collection", Icons.Filled.SupportAgent, onClick = onAdmin)
            }
        }
    }
}

@Composable
private fun HomeProfileAvatar(name: String?, avatarUri: String?, onClick: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val bitmap by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, avatarUri) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try {
                avatarUri?.takeIf { it.isNotBlank() }?.let { uri ->
                    context.contentResolver.openInputStream(android.net.Uri.parse(uri))?.use {
                        android.graphics.BitmapFactory.decodeStream(it)?.asImageBitmap()
                    }
                }
            } catch (_: Exception) { null }
        }
    }
    Box(
        Modifier.size(54.dp).clip(CircleShape)
            .background(BlueMist)
            .border(2.dp, BlueBright, CircleShape)
            .clickable(onClickLabel = "Open profile", onClick = onClick)
            .semantics { contentDescription = "Open profile" },
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(bitmap = bitmap!!, contentDescription = "Open profile", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            val initials = name.orEmpty().trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                .take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("").ifBlank { "S" }
            Text(initials, color = BlueBright, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun HomeStatTile(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier.clip(RoundedCornerShape(Radius.card))
            .background(Surface)
            .border(androidx.compose.foundation.BorderStroke(1.dp, Hairline), RoundedCornerShape(Radius.card))
            .clickable(onClickLabel = "Open $label", onClick = onClick)
            .padding(vertical = Space.md, horizontal = Space.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.xxs)
    ) {
        Icon(icon, contentDescription = null, tint = BlueBright, modifier = Modifier.size(20.dp))
        Text(value, color = Ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, color = Muted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
private fun QuickTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(Radius.card))
            .background(Surface)
            .border(androidx.compose.foundation.BorderStroke(1.dp, Hairline), RoundedCornerShape(Radius.card))
            .clickable(onClickLabel = title, onClick = onClick)
            .padding(Space.lg),
        verticalArrangement = Arrangement.spacedBy(Space.xs)
    ) {
        Box(
            Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(BlueMist),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.material3.Icon(icon, contentDescription = null, tint = Blue, modifier = Modifier.size(22.dp))
        }
        Text(title, color = Ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Muted, style = MaterialTheme.typography.bodySmall)
    }
}

/* ------------------------------------------------------------------------- */
/* Services index                                                             */
/* ------------------------------------------------------------------------- */

@Composable
fun ServicesScreen(
    onContact: () -> Unit,
    onRequest: () -> Unit,
    onReviews: () -> Unit,
    onYoutube: () -> Unit,
    onGuide: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.gutter, vertical = Space.md)
    ) {
        ScreenLead("Student services", "Support, requests and community — all in one place.")
        Spacer(Modifier.height(Space.lg))
        Image(
            painter = painterResource(R.drawable.studymate_community_art),
            contentDescription = null,
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(Radius.card)),
            contentScale = ContentScale.Crop
        )
        Spacer(Modifier.height(Space.lg))
        Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
            ServiceTile("Contact & support", "Reach the administrator on WhatsApp, email or Telegram", Icons.Filled.ContactMail, onClick = onContact)
            ServiceTile("Request a module", "Ask for missing modules or study materials", Icons.Filled.PostAdd, onClick = onRequest)
            ServiceTile("Student reviews", "Read and share honest student feedback", Icons.Filled.RateReview, onClick = onReviews)
            ServiceTile("Student videos", "Lessons and guidance from PerfectZA", Icons.Filled.OndemandVideo, onClick = onYoutube)
            ServiceTile("UNISA Student Guide", "Official links and step-by-step student guidance", Icons.Filled.MenuBook, onClick = onGuide)
        }
        Spacer(Modifier.height(Space.xxl))
    }
}

/* ------------------------------------------------------------------------- */
/* Contact & support                                                          */
/* ------------------------------------------------------------------------- */

@Composable
fun ContactScreen(openExternalLink: (String) -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.gutter, vertical = Space.md)
    ) {
        ScreenLead("Contact & support", "Need help, found a problem or missing materials? Reach out.")
        Spacer(Modifier.height(Space.lg))
        Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
            HubSurface {
                Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    Text("WhatsApp support", style = MaterialTheme.typography.titleMedium, color = Ink, fontWeight = FontWeight.Bold)
                    Text("Chat directly for support or questions about your studies.", style = MaterialTheme.typography.bodyMedium, color = Muted)
                    HubButton(
                        label = "Open WhatsApp",
                        onClick = { openExternalLink("https://wa.me/27738222664") },
                        variant = HubButtonVariant.Primary
                    )
                }
            }
            HubSurface {
                Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    Text("Email support", style = MaterialTheme.typography.titleMedium, color = Ink, fontWeight = FontWeight.Bold)
                    Text("Send a detailed message; you will get a reply as soon as possible.", style = MaterialTheme.typography.bodyMedium, color = Muted)
                    HubButton(
                        label = "Send email",
                        onClick = { openExternalLink("mailto:info@scholentra.co.za") },
                        variant = HubButtonVariant.Primary
                    )
                }
            }
            HubSurface {
                Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    Text("Telegram support", style = MaterialTheme.typography.titleMedium, color = Ink, fontWeight = FontWeight.Bold)
                    Text("Message the administrator on Telegram for quick questions.", style = MaterialTheme.typography.bodyMedium, color = Muted)
                    HubButton(
                        label = "Open Telegram",
                        onClick = { openExternalLink("https://t.me/ndumisomsani") },
                        variant = HubButtonVariant.Primary
                    )
                }
            }
        }
        Spacer(Modifier.height(Space.xxl))
    }
}

/* ------------------------------------------------------------------------- */
/* Module request                                                             */
/* ------------------------------------------------------------------------- */

@Composable
fun RequestScreen(
    busy: Boolean,
    signedIn: Boolean,
    demo: Boolean,
    onSubmit: (String, String, String, String) -> Unit
) {
    var code by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    var name by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    var qualification by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    var notes by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    var validation by androidx.compose.runtime.mutableStateOf("")

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.gutter, vertical = Space.md)
    ) {
        ScreenLead("Request a module", "Tell us which module or study materials are missing.")
        Spacer(Modifier.height(Space.lg))
        if (demo) Notice("Sign in to submit a module request.", false)
        if (!signedIn && !demo) Notice("Please sign in before requesting a module.", true)
        Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
            HubTextField(
                value = code,
                onValueChange = { code = it; validation = "" },
                label = "Module code (required)",
                enabled = !busy
            )
            HubTextField(
                value = name,
                onValueChange = { name = it; validation = "" },
                label = "Module name (required)",
                enabled = !busy
            )
            HubTextField(
                value = qualification,
                onValueChange = { qualification = it },
                label = "Qualification / university (optional)",
                enabled = !busy
            )
            HubTextField(
                value = notes,
                onValueChange = { notes = it },
                label = "Additional details (optional)",
                singleLine = false,
                minLines = 3,
                enabled = !busy
            )
            if (validation.isNotBlank()) Notice(validation, error = true)
            Text(
                "Your request is recorded for the administrator. Your email app will also open with the details ready to send.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted
            )
            HubButton(
                label = "Submit module request",
                enabled = !busy && !demo && signedIn,
                onClick = {
                    if (code.isBlank() || name.isBlank()) validation = "Enter both the module code and module name."
                    else onSubmit(code, name, qualification, notes)
                }
            )
        }
        Spacer(Modifier.height(Space.xxl))
    }
}

/* ------------------------------------------------------------------------- */
/* Downloads                                                                  */
/* ------------------------------------------------------------------------- */

@Composable
fun DownloadsScreen(
    files: List<File>,
    onOpen: (File) -> Unit,
    onSaveToDevice: (File) -> Unit,
    onClear: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val totalBytes = files.sumOf { it.length() }
    val visibleFiles = files.filter { it.name.contains(query.trim(), ignoreCase = true) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.gutter, vertical = Space.lg)
    ) {
        ScreenLead("My files", "Your saved study materials, ready for offline reading.")
        Spacer(Modifier.height(Space.lg))
        HubSurface(color = NavyElevated, radius = Radius.panel) {
            Row(
                Modifier.fillMaxWidth().padding(Space.lg),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.md)
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                    Text("OFFLINE LIBRARY", color = BlueBright, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
                    Text("${files.size} saved file${if (files.size == 1) "" else "s"}", color = Ink, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Total size · ${formatFileSize(totalBytes)}", color = Muted, style = MaterialTheme.typography.bodySmall)
                }
                Icon(Icons.Filled.Download, contentDescription = null, tint = BlueBright, modifier = Modifier.size(34.dp))
            }
        }
        Spacer(Modifier.height(Space.lg))
        HubSearchField(
            query = query,
            onQueryChange = { query = it },
            placeholder = "Search saved files",
            onClear = { query = "" }
        )
        Spacer(Modifier.height(Space.md))
        when {
            files.isEmpty() -> HubStatePanel(
                kind = HubStateKind.Empty,
                title = "No downloaded files yet",
                message = "When you download a study document, it will appear here for offline reading."
            )
            visibleFiles.isEmpty() -> HubStatePanel(
                kind = HubStateKind.Empty,
                title = "No matching files",
                message = "No saved file matches “${query.trim()}”. Try another name.",
                compact = true
            )
            else -> Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
                SectionHeader(title = "Saved documents", subtitle = "${visibleFiles.size} file${if (visibleFiles.size == 1) "" else "s"}")
                visibleFiles.forEach { file ->
                    val fileType = file.extension.uppercase(java.util.Locale.ROOT).ifBlank { "FILE" }
                    val fileIcon = when (fileType) {
                        "PDF" -> Icons.Filled.PictureAsPdf
                        "DOC", "DOCX", "RTF", "ODT", "TXT", "MD" -> Icons.Filled.Description
                        "XLS", "XLSX", "CSV", "ODS" -> Icons.Filled.TableChart
                        "PPT", "PPTX", "ODP" -> Icons.Filled.Slideshow
                        else -> Icons.Filled.InsertDriveFile
                    }
                    CatalogueRow(
                        title = file.name,
                        subtitle = "$fileType · ${formatFileSize(file.length())} · Downloaded ${java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.ROOT).format(java.util.Date(file.lastModified()))}",
                        icon = fileIcon,
                        actionLabel = "Open document",
                        onClick = { onOpen(file) }
                    )
                    TextButton(onClick = { onSaveToDevice(file) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Save to device")
                    }
                }
                HubButton(label = "Clear saved files", onClick = onClear, variant = HubButtonVariant.Danger)
                Text(
                    "Clearing removes the cached copies from this device only. Your account and online materials are not affected.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted
                )
            }
        }
        Spacer(Modifier.height(Space.xxl))
    }
}

@Composable
fun FavoritesScreen(
    allFolders: List<DriveModuleFolder>,
    favorites: Set<String>,
    onOpen: (DriveModuleFolder) -> Unit,
    onToggleFavorite: (DriveModuleFolder) -> Unit,
    onBrowse: () -> Unit
) {
    val saved = allFolders.filter { it.id in favorites }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.gutter, vertical = Space.md)
    ) {
        ScreenLead("Favourites", "Your saved module folders for quick access.")
        Spacer(Modifier.height(Space.lg))
        if (saved.isEmpty()) {
            HubStatePanel(
                kind = HubStateKind.Empty,
                title = "No favourites yet",
                message = "Open Study modules and tap the star beside a module to save it here.",
                actionLabel = "Browse modules",
                onAction = onBrowse
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
                saved.forEach { folder ->
                    ModuleRow(
                        folder = folder,
                        favorite = true,
                        subtitle = "Saved module",
                        onOpen = { onOpen(folder) },
                        onToggleFavorite = { onToggleFavorite(folder) }
                    )
                }
            }
        }
        Spacer(Modifier.height(Space.xxl))
    }
}
