package org.studentmodulehub.app

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/* ------------------------------------------------------------------------- */
/* Shared helpers                                                             */
/* ------------------------------------------------------------------------- */

internal fun formatFileSize(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> String.format(java.util.Locale.ROOT, "%.0f KB", bytes / 1024.0)
    bytes < 1024L * 1024L * 1024L -> String.format(java.util.Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0))
    else -> String.format(java.util.Locale.ROOT, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
}

internal fun initials(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        parts.isEmpty() -> "S"
        parts.size == 1 -> parts[0].take(1).uppercase()
        else -> (parts[0].take(1) + parts[1].take(1)).uppercase()
    }
}

internal fun isOnline(context: Context): Boolean {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
        ?: return true
    val network = manager.activeNetwork ?: return false
    val caps = manager.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

internal fun openPdfExternally(context: Context, file: File): Boolean = try {
    val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
    context.startActivity(
        Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    )
    true
} catch (_: Exception) {
    false
}

internal fun cleanDrivePdfTitle(fileName: String, moduleName: String): String {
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

internal fun drivePdfCategory(fileName: String): String {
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

/* ------------------------------------------------------------------------- */
/* App bar and bottom navigation                                              */
/* ------------------------------------------------------------------------- */

/** Route-level titles used when a stack entry carries no label. */
internal fun defaultTitle(route: String): String = when (route) {
    Routes.HOME -> "Home"
    Routes.MODULES -> "Study modules"
    Routes.FOLDER -> "Module materials"
    Routes.VIEWER -> "Document viewer"
    Routes.DOWNLOADS -> "Downloads"
    Routes.SERVICES -> "Student services"
    Routes.CONTACT -> "Contact & support"
    Routes.REQUEST -> "Request a module"
    Routes.REVIEWS -> "Student reviews"
    Routes.YOUTUBE -> "Student videos"
    Routes.PROFILE -> "My profile"
    Routes.SETTINGS -> "Settings"
    Routes.ADMIN -> "Administrator"
    Routes.COLLEGES -> "Colleges"
    Routes.QUALIFICATIONS -> "Qualifications"
    Routes.MODULE_LIST -> "Modules"
    Routes.MODULE_RECORD -> "Module"
    Routes.SEARCH -> "Search"
    Routes.FAVORITES -> "Favourites"
    else -> "Studymate"
}

@Composable
internal fun HubTopBar(
    title: String,
    canBack: Boolean,
    onBack: () -> Unit,
    onTitleClick: () -> Unit,
    showSearch: Boolean,
    onSearch: () -> Unit,
    onRefresh: () -> Unit,
    refreshing: Boolean,
    onMenuSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Surface)
            .statusBarsPadding()
            .height(56.dp)
            .padding(horizontal = Space.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (canBack) {
            IconButton(onClick = onBack, modifier = Modifier.size(TouchTarget)) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Navigate up", tint = Ink)
            }
        } else {
            Image(
                painter = painterResource(R.drawable.ic_studymate),
                contentDescription = "Studymate home",
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .clickable(onClickLabel = "Go to home", onClick = onTitleClick),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.width(Space.sm))
        }
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).clickable(
                onClickLabel = "Go to home",
                onClick = onTitleClick
            )
        )
        IconButton(onClick = onRefresh, enabled = !refreshing, modifier = Modifier.size(TouchTarget)) {
            Icon(Icons.Filled.Refresh, contentDescription = if (refreshing) "Refreshing study data" else "Refresh study data", tint = if (refreshing) Muted else Teal)
        }
        if (showSearch) {
            IconButton(onClick = onSearch, modifier = Modifier.size(TouchTarget)) {
                Icon(Icons.Filled.Search, contentDescription = "Search the catalogue", tint = Teal)
            }
        }
        Box {
            IconButton(onClick = { onMenuSelect("drawer") }, modifier = Modifier.size(TouchTarget)) {
                Icon(Icons.Filled.Menu, contentDescription = "Open navigation menu", tint = Ink)
            }

        }
    }
}

@Composable
internal fun HubBottomBar(
    selected: HubTab?,
    onSelect: (HubTab) -> Unit,
    onSearch: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().shadow(10.dp).background(Surface).navigationBarsPadding()
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Hairline))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 68.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HubTab.entries.take(2).forEach { tab ->
                BottomTabItem(tab, selected == tab, Modifier.weight(1f)) { onSelect(tab) }
            }
            Box(Modifier.weight(1f).heightIn(min = TouchTarget), contentAlignment = Alignment.Center) {
                FloatingActionButton(
                    onClick = onSearch,
                    modifier = Modifier.size(48.dp).semantics { contentDescription = "Search modules" },
                    shape = CircleShape,
                    containerColor = BlueBright,
                    contentColor = Color.White
                ) {
                    Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(24.dp))
                }
            }
            HubTab.entries.drop(2).forEach { tab ->
                BottomTabItem(tab, selected == tab, Modifier.weight(1f)) { onSelect(tab) }
            }
        }
    }
}

@Composable
private fun BottomTabItem(tab: HubTab, isSelected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier.heightIn(min = TouchTarget)
            .clickable(onClickLabel = "${tab.label} tab", onClick = onClick)
            .semantics { contentDescription = "${tab.label} tab" }
            .padding(vertical = Space.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Box(
            modifier = Modifier.size(width = 48.dp, height = 28.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(if (isSelected) BlueMist else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Icon(tabIcon(tab), contentDescription = null,
                tint = if (isSelected) BlueBright else Muted, modifier = Modifier.size(21.dp))
        }
        Text(tab.label, style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (isSelected) BlueBright else Muted, maxLines = 1)
    }
}

private fun tabIcon(tab: HubTab): ImageVector = when (tab) {
    HubTab.Home -> Icons.Filled.Home
    HubTab.Modules -> Icons.Filled.MenuBook
    HubTab.Downloads -> Icons.Filled.Download
    HubTab.Profile -> Icons.Filled.Person
}

/* ------------------------------------------------------------------------- */
/* List rows                                                                  */
/* ------------------------------------------------------------------------- */

/** A module folder row: opens the folder, star toggles favourite. */
@Composable
internal fun ModuleRow(
    folder: DriveModuleFolder,
    favorite: Boolean,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.card))
            .background(Surface)
            .border(androidx.compose.foundation.BorderStroke(1.dp, Hairline), RoundedCornerShape(Radius.card))
            .clickable(onClickLabel = "Open module ${folder.name}", onClick = onOpen)
            .padding(horizontal = Space.md, vertical = Space.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(NavyMist),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.MenuBook, contentDescription = null, tint = Ink, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(Space.md))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                folder.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                subtitle ?: (if (folder.modifiedAt.isNotBlank()) "Updated ${folder.modifiedAt.take(10)}" else "Study module"),
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            if (favorite) Icons.Filled.Star else Icons.Filled.StarBorder,
            contentDescription = if (favorite) "Remove ${folder.name} from favourites" else "Save ${folder.name} to favourites",
            tint = if (favorite) Teal else Muted,
            modifier = Modifier
                .size(TouchTarget)
                .clip(CircleShape)
                .clickable(onClickLabel = "Toggle favourite", onClick = onToggleFavorite)
                .padding(12.dp)
        )
    }
}

@Composable
internal fun HubLegalFooter(onPrivacy: () -> Unit, onTerms: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Surface)
            .padding(horizontal = Space.sm, vertical = Space.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                "Privacy Policy",
                color = Ink,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClickLabel = "Open Privacy Policy", onClick = onPrivacy)
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            )
            Text("•", color = Teal, style = MaterialTheme.typography.labelSmall)
            Text(
                "Terms & Conditions",
                color = Teal,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClickLabel = "Open Terms and Conditions", onClick = onTerms)
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            )
        }
        Text(
            "Established 2026  ·  © 2026 Studymate",
            color = Muted,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
internal fun ModuleGridCard(
    folder: DriveModuleFolder,
    favorite: Boolean,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(Radius.card))
            .background(Surface)
            .border(androidx.compose.foundation.BorderStroke(1.dp, Hairline), RoundedCornerShape(Radius.card))
            .clickable(onClickLabel = "Open module ${folder.name}", onClick = onOpen)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(NavyMist),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.MenuBook, contentDescription = null, tint = Ink, modifier = Modifier.size(21.dp))
            }
            Spacer(Modifier.weight(1f))
            Icon(
                if (favorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                contentDescription = if (favorite) "Remove ${folder.name} from favourites" else "Save ${folder.name} to favourites",
                tint = if (favorite) Teal else Muted,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable(onClickLabel = "Toggle favourite", onClick = onToggleFavorite)
                    .padding(8.dp)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("STUDY MODULE", color = AccentText, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
            Text(
                folder.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                minLines = 2
            )
            Text(
                if (folder.modifiedAt.isNotBlank()) "Updated ${folder.modifiedAt.take(10)}" else "Learning materials",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                maxLines = 1
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Open module", color = Blue, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = Blue, modifier = Modifier.size(18.dp))
        }
    }
}

/** Generic catalogue row for colleges, qualifications and module records. */
@Composable
internal fun CatalogueRow(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Filled.MenuBook,
    actionLabel: String = "Open",
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.card))
            .background(Surface)
            .border(androidx.compose.foundation.BorderStroke(1.dp, Hairline), RoundedCornerShape(Radius.card))
            .clickable(onClickLabel = actionLabel, onClick = onClick)
            .padding(horizontal = Space.md, vertical = Space.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(BlueMist),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Blue, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(Space.md))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = Gold, modifier = Modifier.size(20.dp))
    }
}

/** Service entry tile used by the services index and home shortcuts. */
@Composable
internal fun ServiceTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.card))
            .background(Surface)
            .border(androidx.compose.foundation.BorderStroke(1.dp, Hairline), RoundedCornerShape(Radius.card))
            .clickable(onClickLabel = title, onClick = onClick)
            .padding(Space.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(TealMist),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Teal, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(Space.md))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Ink)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Muted, maxLines = 2)
        }
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = Gold, modifier = Modifier.size(20.dp))
    }
}

/* ------------------------------------------------------------------------- */
/* Document rows and thumbnails                                               */
/* ------------------------------------------------------------------------- */

@Composable
internal fun FileMetaRow(sizeBytes: String, progress: Pair<Long, Long>?, active: Boolean, paused: Boolean = false) {
    val size = sizeBytes.toLongOrNull()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
        HubBadge(text = "FILE", color = AccentText, background = PaleGold)
        Text(
            if (size != null && size > 0L) formatFileSize(size) else "Document",
            style = MaterialTheme.typography.labelSmall,
            color = Muted
        )
    }
    if (progress != null) {
        val received = progress.first.coerceAtLeast(0L)
        val total = progress.second
        val known = total > 0L
        val percent = if (known) ((received * 100L) / total).toInt().coerceIn(0, 100) else 0
        Column(verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
            Text(
                if (active) {
                    if (paused) "Paused · $percent%" else if (known) "Downloading… $percent%" else "Downloading… ${formatFileSize(received)}"
                } else "Downloaded",
                style = MaterialTheme.typography.labelSmall,
                color = if (active) Blue else Success
            )
            if (known) Text("${formatFileSize(received)} / ${formatFileSize(total)}", style = MaterialTheme.typography.labelSmall, color = Muted)
            HubProgressBar(fraction = if (known) percent / 100f else null)
        }
    }
}

/**
 * Document row for study materials with separate Download and open and
 * Save to device actions.
 */
@Composable
internal fun DocumentRow(
    pdf: DriveFolderPdf,
    folderId: String,
    backend: Backend,
    moduleName: String,
    progress: Pair<Long, Long>?,
    active: Boolean,
    paused: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = true,
    onPreview: () -> Unit,
    onDownload: () -> Unit,
    onSaveToDevice: () -> Unit,
    onTogglePause: () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.card))
            .background(Surface)
            .border(androidx.compose.foundation.BorderStroke(1.dp, Hairline), RoundedCornerShape(Radius.card))
            .clickable(onClickLabel = "Download and open ${cleanDrivePdfTitle(pdf.name, moduleName)}", onClick = onDownload)
            .padding(Space.md),
        verticalAlignment = Alignment.Top
    ) {
        DrivePdfPreviewThumbnail(
            pdf = pdf,
            folderId = folderId,
            backend = backend,
            modifier = Modifier
                .width(if (compact) 76.dp else 96.dp)
                .height(if (compact) 100.dp else 126.dp),
            onClick = onPreview
        )
        Spacer(Modifier.width(Space.md))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Text(
                cleanDrivePdfTitle(pdf.name, moduleName),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                drivePdfCategory(pdf.name),
                style = MaterialTheme.typography.labelSmall,
                color = Teal,
                fontWeight = FontWeight.SemiBold
            )
            FileMetaRow(pdf.sizeBytes, progress, active, paused)
            HubButton(
                label = if (active) { if (paused) "Paused" else "Downloading…" } else "Download and open",
                onClick = onDownload,
                enabled = enabled && !active,
                variant = HubButtonVariant.Primary,
                fullWidth = true
            )
            TextButton(
                onClick = onSaveToDevice,
                enabled = enabled && !active,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(Space.xs))
                Text("Save to device")
            }
            if (active) {
                androidx.compose.material3.TextButton(onClick = onTogglePause) {
                    Text(if (paused) "Resume download" else "Pause download")
                }
            }
        }
    }
}

private fun decodeDrivePdfThumbnail(file: File): Bitmap? {
    if (!file.isFile || file.length() <= 0L) return null
    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    android.graphics.BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val sample = maxOf(1, maxOf(bounds.outWidth, bounds.outHeight) / 900)
    val options = android.graphics.BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.RGB_565
    }
    return android.graphics.BitmapFactory.decodeFile(file.absolutePath, options)
}

@Composable
internal fun DrivePdfPreviewThumbnail(
    pdf: DriveFolderPdf,
    folderId: String,
    backend: Backend,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val fileType = pdf.name.substringAfterLast('.', "").uppercase(java.util.Locale.ROOT)
        .ifBlank { "FILE" }
    val fileIcon = when (fileType) {
        "PDF" -> Icons.Filled.PictureAsPdf
        "DOC", "DOCX", "RTF", "ODT", "TXT", "MD" -> Icons.Filled.Description
        "XLS", "XLSX", "CSV", "ODS" -> Icons.Filled.TableChart
        "PPT", "PPTX", "ODP" -> Icons.Filled.Slideshow
        else -> Icons.Filled.InsertDriveFile
    }
    val tint = when (fileType) {
        "PDF" -> Color(0xFFB42318)
        "DOC", "DOCX", "RTF", "ODT" -> Color(0xFF185ABD)
        "XLS", "XLSX", "CSV", "ODS" -> Color(0xFF188038)
        "PPT", "PPTX", "ODP" -> Color(0xFFD24726)
        else -> Blue
    }
    val thumbnailFile = File(
        studymateCacheDirectory(context, "thumbnails"),
        drivePdfPreviewCacheKey(pdf.id, folderId, pdf.sizeBytes + ":" + pdf.modifiedAt) + ".jpg"
    )
    val thumbnailState by produceState<Pair<Bitmap?, Boolean>>(
        initialValue = null to true, pdf.id, folderId, pdf.sizeBytes, pdf.modifiedAt
    ) {
        value = withContext(Dispatchers.IO) {
            try {
                backend.downloadDrivePdfThumbnail(pdf.id, folderId, thumbnailFile)
                decodeDrivePdfThumbnail(thumbnailFile) to false
            } catch (_: Exception) {
                null to false
            }
        }
    }
    val thumbnail = thumbnailState.first
    val thumbnailLoading = thumbnailState.second

    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFEDF1F7))
            .clickable(onClickLabel = "Download and open $fileType document", onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (thumbnail != null) {
            Image(
                bitmap = thumbnail!!.asImageBitmap(),
                contentDescription = "$fileType document preview",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else if (thumbnailLoading) {
            androidx.compose.material3.CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = Blue,
                strokeWidth = 2.dp
            )
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(fileIcon, contentDescription = "$fileType file", tint = tint, modifier = Modifier.size(34.dp))
                Text(fileType, color = tint, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun DocumentGridCard(
    pdf: DriveFolderPdf,
    folderId: String,
    backend: Backend,
    moduleName: String,
    progress: Pair<Long, Long>?,
    active: Boolean,
    paused: Boolean,
    enabled: Boolean,
    onDownload: () -> Unit,
    onSaveToDevice: () -> Unit,
    onTogglePause: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.card))
            .background(Surface)
            .border(androidx.compose.foundation.BorderStroke(1.dp, Hairline), RoundedCornerShape(Radius.card))
            .padding(Space.sm),
        verticalArrangement = Arrangement.spacedBy(Space.xs)
    ) {
        DrivePdfPreviewThumbnail(
            pdf = pdf,
            folderId = folderId,
            backend = backend,
            modifier = Modifier.fillMaxWidth().height(166.dp),
            onClick = onDownload
        )
        Text(
            cleanDrivePdfTitle(pdf.name, moduleName),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = Ink,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            drivePdfCategory(pdf.name),
            style = MaterialTheme.typography.labelSmall,
            color = Teal,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        FileMetaRow(pdf.sizeBytes, progress, active, paused)
        HubButton(
            label = if (active) { if (paused) "Paused" else "Downloading…" } else "Download and open",
            onClick = onDownload,
            enabled = enabled && !active,
            variant = HubButtonVariant.Primary,
            fullWidth = true
        )
        TextButton(
            onClick = onSaveToDevice,
            enabled = enabled && !active,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(Space.xs))
            Text("Save to device")
        }
        if (active) {
            androidx.compose.material3.TextButton(onClick = onTogglePause, modifier = Modifier.fillMaxWidth()) {
                Text(if (paused) "Resume download" else "Pause download")
            }
        }
    }
}

/* ------------------------------------------------------------------------- */
/* Misc shared branding                                                       */
/* ------------------------------------------------------------------------- */

@Composable
internal fun Brand(onDark: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.md)) {
        Image(
            painter = painterResource(R.drawable.ic_studymate),
            contentDescription = "Studymate graduation cap logo",
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(18.dp))
                .border(1.dp, Gold.copy(alpha = 0.75f), RoundedCornerShape(16.dp)),
            contentScale = ContentScale.Crop
        )
        Column {
            Text("STUDY", fontWeight = FontWeight.Bold, color = if (onDark) Color.White else Ink, style = MaterialTheme.typography.labelLarge)
            Text("MATE", fontWeight = FontWeight.ExtraBold, color = Gold, style = MaterialTheme.typography.titleMedium)
            Text("Learn • Access • Succeed", style = MaterialTheme.typography.bodySmall, color = if (onDark) SoftGold else Muted)
        }
    }
}

@Composable
internal fun GoldDivider(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.studymate_divider),
        contentDescription = null,
        modifier = modifier.width(132.dp).height(26.dp),
        contentScale = ContentScale.Fit
    )
}

@Composable
internal fun Notice(text: String, error: Boolean = false) {
    androidx.compose.foundation.layout.Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.small))
            .background(if (error) DangerMist else PaleGold)
            .border(
                androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (error) Danger.copy(alpha = 0.4f) else SoftGold.copy(alpha = 0.7f)
                ),
                RoundedCornerShape(Radius.small)
            )
            .padding(Space.md)
    ) {
        Text(
            if (error) "Something needs attention" else "Notice",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (error) Danger else AccentText
        )
        Text(text, style = MaterialTheme.typography.bodyMedium, color = if (error) Danger else Ink)
    }
}

/** Circular monogram used where no photo exists (original artwork, no stock faces). */
@Composable
internal fun Monogram(name: String, size: Int = 56, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(Navy)
            .border(2.dp, Gold, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            initials(name),
            color = Gold,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { contentDescription = "Profile monogram for $name" }
        )
    }
}

/* ------------------------------------------------------------------------- */
/* Compatibility components (used by AdminPanel and YoutubeHub)               */
/* ------------------------------------------------------------------------- */

@Composable
internal fun PageHeader(title: String, subtitle: String, onDark: Boolean = false) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = if (onDark) androidx.compose.ui.graphics.Color.White else Ink
        )
        if (subtitle.isNotBlank()) {
            Text(subtitle, color = if (onDark) SoftGold else Muted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
internal fun HubCard(title: String, body: String, action: String, onClick: () -> Unit) {
    HubCard(title, body, action, onClick, Modifier)
}

@Composable
internal fun HubCard(title: String, body: String, action: String, onClick: () -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(Radius.card)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.99f else 1f,
        animationSpec = tween(140),
        label = "hub-card-press"
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer(scaleX = pressScale, scaleY = pressScale)
            .shadow(if (pressed) 4.dp else 1.dp, shape)
            .clip(shape)
            .background(Surface)
            .border(androidx.compose.foundation.BorderStroke(1.dp, Hairline), shape)
            .clickable(interactionSource = interactionSource, indication = null, onClickLabel = action, onClick = onClick)
            .padding(Space.lg),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(15.dp)).background(PaleGold),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.MenuBook, contentDescription = null, tint = Ink, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.width(Space.md))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Ink, maxLines = 2)
            if (body.isNotBlank()) Text(body, style = MaterialTheme.typography.bodySmall, color = Muted, maxLines = 3)
            Text(action, color = Blue, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}


/**
 * Compact floating contact launcher. It stays inside the Scaffold content area,
 * above the fixed bottom navigation, and expands only when requested.
 */
@Composable
internal fun HubFloatingContact(
    modifier: Modifier = Modifier,
    openExternalLink: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(Space.sm)
    ) {
        if (expanded) {
            ContactActionRow("WhatsApp", Icons.Filled.Chat) {
                expanded = false
                openExternalLink("https://wa.me/27738222664")
            }
            ContactActionRow("Telegram", Icons.Filled.Send) {
                expanded = false
                openExternalLink("https://t.me/ndumisomsani")
            }
            ContactActionRow("Email support", Icons.Filled.Email) {
                expanded = false
                openExternalLink("mailto:info@scholentra.co.za")
            }
        }
        FloatingActionButton(
            onClick = { expanded = !expanded },
            containerColor = Navy,
            contentColor = Gold
        ) {
            Icon(
                if (expanded) Icons.Filled.Close else Icons.Filled.SupportAgent,
                contentDescription = if (expanded) "Close contact options" else "Open contact options"
            )
        }
    }
}

@Composable
private fun ContactActionRow(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.sm)
    ) {
        Text(
            label,
            color = Ink,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier
                .clip(RoundedCornerShape(Radius.small))
                .background(Surface)
                .border(1.dp, Hairline, RoundedCornerShape(Radius.small))
                .padding(horizontal = Space.md, vertical = Space.sm)
        )
        SmallFloatingActionButton(
            onClick = onClick,
            containerColor = Surface,
            contentColor = Ink
        ) {
            Icon(icon, contentDescription = label)
        }
    }
}

@Composable
internal fun HubNavigationDrawer(
    currentRoute: String,
    isAdmin: Boolean = false,
    onSelect: (String) -> Unit
) {
    ModalDrawerSheet(drawerContainerColor = Surface) {
        Column(Modifier.fillMaxWidth().padding(horizontal = Space.md, vertical = Space.lg)) {
            Text("STUDYMATE", color = Ink, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("Your study companion", color = Muted, style = MaterialTheme.typography.bodySmall)
        }
        androidx.compose.material3.HorizontalDivider(color = Hairline)
        val groups = buildList {
            add("STUDY" to listOf(
                "Home" to ("home" to Routes.HOME),
                "Modules" to ("modules" to Routes.MODULES),
                "Favourites" to ("favorites" to Routes.FAVORITES),
                "Downloads" to ("downloads" to Routes.DOWNLOADS),
                "UNISA Student Guide" to ("guide" to Routes.STUDENT_GUIDE)
            ))
            add("SUPPORT" to listOf(
                "Student services" to ("services" to Routes.SERVICES),
                "Request a module" to ("request" to Routes.REQUEST),
                "Student reviews" to ("reviews" to Routes.REVIEWS),
                "Student videos" to ("youtube" to Routes.YOUTUBE),
                "Contact & support" to ("contact" to Routes.CONTACT)
            ))
            add("ACCOUNT" to listOf(
                "My profile" to ("profile" to Routes.PROFILE),
                "Settings" to ("settings" to Routes.SETTINGS),
                "About the founder" to ("founder" to Routes.FOUNDER)
            ))
            if (isAdmin) add("ADMIN" to listOf("Admin control center" to ("admin" to Routes.ADMIN)))
        }
        groups.forEach { (heading, destinations) ->
            Text(
                heading,
                color = AccentText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = Space.lg, top = Space.md, bottom = Space.xs)
            )
            destinations.forEach { (label, destination) ->
                val (action, route) = destination
                NavigationDrawerItem(
                    label = { Text(label) },
                    selected = currentRoute == route,
                    onClick = { onSelect(action) },
                    modifier = Modifier.padding(horizontal = Space.sm, vertical = 1.dp)
                )
            }
        }
        Spacer(Modifier.height(Space.md))
        androidx.compose.material3.HorizontalDivider(color = Hairline)
        Text(
            "Independent student-support resource · Not affiliated with UNISA",
            color = Muted,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(Space.lg)
        )
    }
}
