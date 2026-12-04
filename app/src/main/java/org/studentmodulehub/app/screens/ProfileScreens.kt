package org.studentmodulehub.app

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/* ------------------------------------------------------------------------- */
/* Profile                                                                    */
/* ------------------------------------------------------------------------- */

@Composable
fun ProfileScreen(
    profile: Profile?,
    isAdmin: Boolean,
    onFavorites: () -> Unit,
    onCatalogue: () -> Unit,
    onSettings: () -> Unit,
    onAdmin: () -> Unit,
    onSignOut: () -> Unit,
    avatarUri: String? = null,
    onChangeAvatar: (String) -> Unit = {},
    onRemoveAvatar: () -> Unit = {}
) {
    val context = LocalContext.current
    val avatarBitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, avatarUri) {
        value = withContext(Dispatchers.IO) {
            try {
                avatarUri?.takeIf { it.isNotBlank() }?.let { uri ->
                    context.contentResolver.openInputStream(Uri.parse(uri))?.use {
                        BitmapFactory.decodeStream(it)?.asImageBitmap()
                    }
                }
            } catch (_: Exception) { null }
        }
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) { }
            onChangeAvatar(uri.toString())
        }
    }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.gutter, vertical = Space.md)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(170.dp)
                .clip(RoundedCornerShape(Radius.panel))
        ) {
            Image(
                painter = painterResource(R.drawable.profile_frame),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(Modifier.fillMaxSize().background(Navy.copy(alpha = 0.35f)))
            Row(
                modifier = Modifier.align(Alignment.BottomStart).padding(Space.lg),
                horizontalArrangement = Arrangement.spacedBy(Space.md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (avatarBitmap != null) {
                    Image(
                        bitmap = avatarBitmap!!,
                        contentDescription = "Student profile picture",
                        modifier = Modifier.size(58.dp).clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Monogram(name = profile?.name?.ifBlank { "Student" } ?: "Student", size = 58)
                }
                Column(verticalArrangement = Arrangement.spacedBy(Space.xxs)) {
                    Text(
                        profile?.name?.ifBlank { "Student" } ?: "Student",
                        style = MaterialTheme.typography.headlineSmall,
                        color = androidx.compose.ui.graphics.Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        profile?.email.orEmpty().ifBlank { "Not signed in" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoftGold
                    )
                    HubBadge(
                        text = (profile?.role ?: "student").uppercase(),
                        color = Navy,
                        background = PaleGold
                    )
                }
            }
        }
        Spacer(Modifier.height(Space.md))
        HubSurface {
            Column(Modifier.fillMaxWidth().padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                Text("Profile picture", style = MaterialTheme.typography.titleMedium, color = Navy)
                Text("Choose a picture from your device. It is saved on this device.", style = MaterialTheme.typography.bodySmall, color = Muted)
                HubButton(label = "Change profile picture", onClick = { imagePicker.launch(arrayOf("image/*")) })
                if (!avatarUri.isNullOrBlank()) {
                    HubButton(label = "Remove picture", onClick = onRemoveAvatar, variant = HubButtonVariant.Secondary)
                }
            }
        }
        Spacer(Modifier.height(Space.lg))
        Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
            ServiceTile("Favourites", "Your saved module folders", Icons.Filled.Star, onClick = onFavorites)
            ServiceTile("Browse the catalogue", "Colleges, qualifications and modules", Icons.Filled.MenuBook, onClick = onCatalogue)
            ServiceTile("Settings", "App information and preferences", Icons.Filled.Settings, onClick = onSettings)
            if (isAdmin) {
                ServiceTile("Administrator tools", "Manage catalogue records and collection", Icons.Filled.AdminPanelSettings, onClick = onAdmin)
            }
            HubButton(
                label = "Sign out",
                onClick = onSignOut,
                variant = HubButtonVariant.Danger,
                icon = Icons.Filled.Logout
            )
        }
        Spacer(Modifier.height(Space.xxl))
    }
}

/* ------------------------------------------------------------------------- */
/* Settings                                                                   */
/* ------------------------------------------------------------------------- */

@Composable
fun SettingsScreen(
    profile: Profile?,
    onReplayOnboarding: () -> Unit,
    onClearDownloads: () -> Unit,
    onPrivacyPolicy: () -> Unit,
    onTermsOfService: () -> Unit,
    onStudentGuide: () -> Unit = {},
    onContactSupport: () -> Unit = {},
    onAboutCreator: () -> Unit = {},
    onSignOut: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.gutter, vertical = Space.md)
    ) {
        ScreenLead("Settings", "App information, diagnostics and preferences.")
        Spacer(Modifier.height(Space.lg))

        Text("ABOUT", style = MaterialTheme.typography.labelMedium, color = AccentText, fontWeight = FontWeight.ExtraBold)
        HubSurface {
            Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                SettingRow("Application", "Student Module Hub")
                SettingRow("Version", "${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})")
                SettingRow("Package", BuildConfig.APPLICATION_ID)
                SettingRow("Account", profile?.email ?: "Not signed in")
                Text(
                    "Independent student-support resource. Not affiliated with UNISA.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted
                )
            }
        }
        Spacer(Modifier.height(Space.lg))

        Text("GOOGLE SIGN-IN STATUS", style = MaterialTheme.typography.labelMedium, color = AccentText, fontWeight = FontWeight.ExtraBold)
        HubSurface {
            Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                SettingRow("Web client ID", if (GoogleNativeSignIn.configured) "Configured for this build" else "Not configured in this build")
                Text(
                    if (GoogleNativeSignIn.configured)
                        "Native Google sign-in is enabled. If the account picker does not appear, check that a Google account is added in Android settings."
                    else
                        "This build has no Google Web client ID injected, so the Google button will explain that sign-in is not configured. Release builds from CI include it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted
                )
            }
        }
        Spacer(Modifier.height(Space.lg))

        Text("PREFERENCES", style = MaterialTheme.typography.labelMedium, color = AccentText, fontWeight = FontWeight.ExtraBold)
        Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
            ServiceTile("Replay the introduction", "See the onboarding screens again", Icons.Filled.Refresh, onClick = onReplayOnboarding)
            ServiceTile("Clear saved files", "Remove cached study PDFs from this device", Icons.Filled.Folder, onClick = onClearDownloads)
            ServiceTile("Privacy Policy", "How the app handles your information", Icons.Filled.Settings, onClick = onPrivacyPolicy)
            ServiceTile("Terms of Service", "Rules and conditions for using the app", Icons.Filled.MenuBook, onClick = onTermsOfService)
            ServiceTile("UNISA Student Guide", "Applications, registration, fees and student support", Icons.Filled.MenuBook, onClick = onStudentGuide)
            ServiceTile("Contact support", "Get help or report an app problem", Icons.Filled.Settings, onClick = onContactSupport)
            ServiceTile("About the creator", "Learn who is behind Student Module Hub", Icons.Filled.AdminPanelSettings, onClick = onAboutCreator)
            HubButton(label = "Sign out", onClick = onSignOut, variant = HubButtonVariant.Danger, icon = Icons.Filled.Logout)
        }
        Spacer(Modifier.height(Space.xxl))
    }
}

@Composable
private fun SettingRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = Space.xxs)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Muted, modifier = Modifier.weight(1f))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = Navy,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
    }
}

/* ------------------------------------------------------------------------- */
/* Reviews and admin wrappers                                                 */
/* ------------------------------------------------------------------------- */

@Composable
fun ReviewsScreen(backend: Backend, profile: Profile, onBack: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.gutter, vertical = Space.md)
    ) {
        StudentReviewsScreen(backend, profile, onBack)
    }
}

@Composable
fun AdminScreen(backend: Backend, onExit: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.gutter, vertical = Space.md)
    ) {
        AdminPanel(backend, onExit)
    }
}


/* ------------------------------------------------------------------------- */
/* Founder profile                                                            */
/* ------------------------------------------------------------------------- */

@Composable
fun FounderProfileScreen() {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = Space.gutter, vertical = Space.lg),
        verticalArrangement = Arrangement.spacedBy(Space.lg)
    ) {
        ScreenLead("About the creator", "Meet the person behind Student Module Hub.")
        HubSurface {
            Column(
                Modifier.fillMaxWidth().padding(Space.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Space.md)
            ) {
                Monogram("Ndumiso Msani", size = 92)
                Text("Ndumiso Msani", style = MaterialTheme.typography.headlineSmall,
                    color = Navy, fontWeight = FontWeight.Bold)
                Text("Founder of Student Module Hub", style = MaterialTheme.typography.titleMedium,
                    color = Teal)
                Text(
                    "Student Module Hub was created to make it easier for UNISA students to find, organise and access study resources in one place.",
                    style = MaterialTheme.typography.bodyMedium, color = Muted
                )
                Text(
                    "The platform is an independent student-support resource and is not affiliated with or endorsed by UNISA.",
                    style = MaterialTheme.typography.bodySmall, color = Muted
                )
            }
        }
        HubSurface {
            Column(Modifier.padding(Space.lg), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                Text("The purpose", style = MaterialTheme.typography.titleMedium, color = Navy)
                Text(
                    "Our aim is to support students by bringing study materials, module information, downloads and practical student guidance together in one accessible app.",
                    style = MaterialTheme.typography.bodyMedium, color = Muted
                )
            }
        }
    }
}
