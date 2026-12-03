package org.studentmodulehub.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun PrivacyPolicyScreen() {
    LegalDocument(title = "Privacy Policy") {
        LegalParagraph("Last updated: 3 December 2026")
        LegalParagraph("This Privacy Policy explains how Student Module Hub (the app, we or us) handles information when you use the Android application and its related services. For privacy questions, contact msanindumiso@gmail.com.")
        LegalHeading("Information we handle")
        LegalParagraph("Account information: information needed to create and maintain an account, such as your email address and authentication identifiers.")
        LegalParagraph("Study and app information: module selections, preferences, saved items, download activity and information you submit through app features.")
        LegalParagraph("Google account information: if you choose Google sign-in or Google Drive connection, the relevant Google account identifiers and basic profile details returned during authorisation.")
        LegalParagraph("Drive connection information: the Drive folder you select, connection status and the credentials required to maintain that connection securely.")
        LegalParagraph("Technical information: service and diagnostic information necessary to operate, protect and troubleshoot the app.")
        LegalHeading("How Google user data is accessed and used")
        LegalParagraph("Google account and Drive access is optional and initiated by you. For the folder-connection feature, the app uses Google's OAuth authorisation flow and the Google Drive file access permission requested by the app. The app uses the authorisation to identify the account, verify the folder you selected, and support the Drive storage functions you enabled. It does not use Google user data for advertising, sell it, or use it to build advertising profiles.")
        LegalParagraph("OAuth refresh credentials are stored in the service's protected secret storage. Access tokens are used by the service to perform the authorised Drive operations. The app's access is limited by the Google permissions granted and the selected folder workflow. You can revoke the app's Google access from your Google Account security settings.")
        LegalHeading("Storage and service providers")
        LegalParagraph("App account and operational data are processed using Supabase services. Google services are used when you choose Google sign-in or Drive features. The public information pages are hosted through GitHub Pages. These providers process information as needed to deliver their services and under their respective terms and privacy policies. We do not sell personal information.")
        LegalHeading("Sharing")
        LegalParagraph("We do not sell or rent personal information. Information is shared with service providers only where necessary to operate the app, with Google when you initiate Google features, or where disclosure is required by law or necessary to protect the security and rights of users and the service.")
        LegalHeading("Retention and security")
        LegalParagraph("Information is retained for as long as needed to provide the service, maintain account and security records, meet legal obligations, and resolve disputes. We use access controls and protected storage for sensitive credentials. No internet service can guarantee absolute security.")
        LegalHeading("Your choices and requests")
        LegalParagraph("You may choose not to connect Google Drive, revoke Google permissions, and contact us to request access to, correction of, or deletion of personal information associated with your account. We may need to retain limited records where required for security, legal or operational reasons.")
        LegalHeading("Children")
        LegalParagraph("The app is intended for students and is not designed to collect personal information from children under 13. If you believe a child has provided personal information, contact us so that the matter can be reviewed.")
        LegalHeading("Changes")
        LegalParagraph("This policy may be updated as app features or legal requirements change. The latest version will be published on the Student Module Hub website with a revised date.")
        LegalParagraph("Contact: msanindumiso@gmail.com")
    }
}

@Composable
fun TermsOfServiceScreen() {
    LegalDocument(title = "Terms of Service") {
        LegalParagraph("Last updated: 3 December 2026")
        LegalParagraph("These Terms apply to your use of the Student Module Hub Android application and related services. By using the app, you agree to these Terms. If you do not agree, do not use the app.")
        LegalHeading("Purpose of the app")
        LegalParagraph("Student Module Hub provides tools to organise academic modules, study materials, documents and downloads. Availability of particular features and content may change as the service develops.")
        LegalHeading("Independent service")
        LegalParagraph("Student Module Hub is an independent student-support application. It is not affiliated with, endorsed by, or an official service of the University of South Africa (UNISA) or any other institution. Institution names and course information are used only to identify relevant academic information.")
        LegalHeading("Accounts and security")
        LegalParagraph("You are responsible for providing accurate account information, protecting access to your account and notifying support if you believe your account has been compromised. Do not share passwords, authentication codes or private access links.")
        LegalHeading("Acceptable use")
        LegalParagraph("You must use the app lawfully. Do not attempt to gain unauthorised access, disrupt the service, upload malicious content, infringe intellectual property rights, or misuse another person's account or materials. You are responsible for ensuring that you have permission to upload, store or share material you provide.")
        LegalHeading("Third-party services and content")
        LegalParagraph("The app may connect to Google Drive and other third-party services. Your use of those services is also governed by their own terms. We do not control third-party availability, content or policies. Study materials and academic information may be incomplete, outdated or subject to change; always confirm official requirements with the relevant institution.")
        LegalHeading("Intellectual property")
        LegalParagraph("The app's software, design and original branding are protected by applicable intellectual property laws. You retain rights in content you own and submit. You must not copy, redistribute or commercially exploit app materials or third-party content without permission.")
        LegalHeading("Availability and disclaimers")
        LegalParagraph("The service is provided on an as-available basis. We do not guarantee uninterrupted operation, error-free content, or that the app will meet every academic or technical requirement. To the extent permitted by law, we disclaim implied warranties. Nothing in these Terms excludes rights or remedies that cannot lawfully be excluded.")
        LegalHeading("Limitation of liability")
        LegalParagraph("To the extent permitted by applicable law, we are not liable for indirect or consequential loss arising from use of the app, third-party services, or reliance on information provided through the app. This does not limit liability where the law does not permit such limitation.")
        LegalHeading("Suspension and changes")
        LegalParagraph("We may suspend access where necessary to protect users, investigate misuse, comply with law or maintain the service. We may update these Terms when the app changes. Continued use after updated Terms are published constitutes acceptance where permitted by law.")
        LegalHeading("Contact")
        LegalParagraph("For questions about these Terms, contact msanindumiso@gmail.com.")
    }
}

@Composable
private fun LegalDocument(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = Space.gutter, vertical = Space.lg),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium, color = Navy, fontWeight = FontWeight.Bold)
        content()
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun LegalHeading(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = Navy, fontWeight = FontWeight.Bold)
}

@Composable
private fun LegalParagraph(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = Navy.copy(alpha = 0.88f))
}
