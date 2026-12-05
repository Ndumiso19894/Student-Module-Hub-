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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContactMail
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.PostAdd
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
    recentFolders: List<DriveModuleFolder>,
    favoriteCount: Int,
    downloadCount: Int,
    onSearch: () -> Unit,
    onOpenModules: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenServices: () -> Unit,
    onOpenFolder: (DriveModuleFolder) -> Unit,
    onOpenReviews: () -> Unit,
    onRequest: () -> Unit,
    onContact: () -> Unit,
    onYoutube: () -> Unit,
    onStudentGuide: () -> Unit,
    onAdmin: () -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = Space.gutter, end = Space.gutter, top = Space.md, bottom = Space.xxl
            ),
            verticalArrangement = Arrangement.spacedBy(Space.md)
        ) {
            item {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(196.dp)
                        .clip(RoundedCornerShape(Radius.panel))
                ) {
                    Image(
                        painter = painterResource(R.drawable.studymate_dashboard_art),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.horizontalGradient(
                                listOf(Navy.copy(alpha = 0.62f), Navy.copy(alpha = 0.16f))
                            )
                        )
                    )
                    Column(
                        Modifier.fillMaxSize().padding(Space.lg),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                            Image(
                                painter = painterResource(R.drawable.ic_studymate),
                                contentDescription = null,
                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Column {
                                Text("STUDY", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                Text("MATE", color = Gold, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                            Text(
                                "Hello, ${profile?.name?.substringBefore(' ')?.ifBlank { "Student" } ?: "Student"}",
                                color = Color.White,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Your learning journey starts here.",
                                color = SoftGold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
            item {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Radius.small))
                            .background(Surface)
                            .border(androidx.compose.foundation.BorderStroke(1.dp, Hairline), RoundedCornerShape(Radius.small))
                            .clickable(onClickLabel = "Search the catalogue", onClick = onSearch)
                            .padding(horizontal = Space.md, vertical = Space.md),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        androidx.compose.material3.Icon(
                            Icons.Filled.Search,
                            contentDescription = null,
                            tint = Muted,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(Space.sm))
                        Text(
                            "Search modules, codes and materials",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Muted
                        )
                    }
                    Text(
                        "Tap the search bar to explore the catalogue",
                        style = MaterialTheme.typography.labelSmall,
                        color = Muted,
                        modifier = Modifier.padding(top = Space.xs, start = Space.sm)
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                    QuickTile("Modules", "Browse & study", Icons.Filled.MenuBook, Modifier.weight(1f), onOpenModules)
                    QuickTile("Favourites", "$favoriteCount saved", Icons.Filled.Star, Modifier.weight(1f), onOpenFavorites)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                    QuickTile("Downloads", "Offline access", Icons.Filled.Download, Modifier.weight(1f), onOpenDownloads)
                    QuickTile("Services", "Student support", Icons.Filled.SupportAgent, Modifier.weight(1f), onOpenServices)
                }
            }
            item {
                HubSurface {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(Space.lg),
                        horizontalArrangement = Arrangement.spacedBy(Space.lg),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
                            Text("SAVED FOR STUDY", color = AccentText, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            Text("$favoriteCount favourites", color = Ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Box(Modifier.width(1.dp).height(38.dp).background(Hairline))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
                            Text("OFFLINE LIBRARY", color = AccentText, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            Text("$downloadCount saved files", color = Ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            item {
                SectionHeader(
                    title = "Continue studying",
                    subtitle = if (recentFolders.isEmpty()) "Your module folders will appear here" else "Pick up with a recently updated module",
                    actionLabel = "View all",
                    onAction = onOpenModules
                )
            }
            if (recentFolders.isEmpty()) {
                item {
                    HubStatePanel(
                        kind = HubStateKind.Empty,
                        title = "No recent modules yet",
                        message = "Open the study library to browse your modules. Your most recently updated folders will appear here.",
                        actionLabel = "Browse modules",
                        onAction = onOpenModules,
                        compact = true
                    )
                }
            } else {
                item {
                    LazyRow(
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp),
                        horizontalArrangement = Arrangement.spacedBy(Space.md)
                    ) {
                        items(recentFolders.take(5), key = { it.id }) { folder ->
                            ModuleGridCard(
                                folder = folder,
                                favorite = false,
                                modifier = Modifier.width(238.dp),
                                onOpen = { onOpenFolder(folder) },
                                onToggleFavorite = { }
                            )
                        }
                    }
                }
            }
            item {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(Radius.card))
                ) {
                    Image(
                        painter = painterResource(R.drawable.studymate_community_art),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(listOf(Color.Transparent, Navy.copy(alpha = 0.9f)))
                        )
                    )
                    Column(
                        Modifier.align(Alignment.BottomStart).padding(Space.lg),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text("STUDENT COMMUNITY", color = SoftGold, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
                        Text("Student reviews", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Read and submit honest feedback", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
                    }
                }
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
                ServiceTile("UNISA Student Guide", "Applications, registration, fees, myUnisa, assignments and exams", Icons.Filled.MenuBook, onClick = onStudentGuide)
            }
            if (profile?.role == "admin") {
                item {
                    ServiceTile("Administrator tools", "Manage catalogue records and collection", Icons.Filled.SupportAgent, onClick = onAdmin)
                }
            }
        }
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
                        onClick = { openExternalLink("mailto:msanindumiso@gmail.com") },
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
    onClear: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.gutter, vertical = Space.md)
    ) {
        ScreenLead("My files", "Study PDFs kept on this device after you open them.")
        Spacer(Modifier.height(Space.lg))
        if (files.isEmpty()) {
            HubStatePanel(
                kind = HubStateKind.Empty,
                title = "No saved PDFs yet",
                message = "When you open a study document it is stored on your device and appears here, ready for offline reading."
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
                files.forEach { file ->
                    CatalogueRow(
                        title = file.name,
                        subtitle = "PDF · ${formatFileSize(file.length())} · Saved ${java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.ROOT).format(java.util.Date(file.lastModified()))}",
                        icon = Icons.Filled.MenuBook,
                        actionLabel = "Open PDF",
                        onClick = { onOpen(file) }
                    )
                }
                HubButton(label = "Clear saved files", onClick = onClear, variant = HubButtonVariant.Danger)
                Text(
                    "Clearing removes the cached copies from this device only. Your account and materials are not affected.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted
                )
            }
        }
        Spacer(Modifier.height(Space.xxl))
    }
}

/* ------------------------------------------------------------------------- */
/* Favourites                                                                 */
/* ------------------------------------------------------------------------- */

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
