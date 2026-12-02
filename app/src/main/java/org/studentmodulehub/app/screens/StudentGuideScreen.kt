package org.studentmodulehub.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class GuideItem(
    val title: String,
    val summary: String,
    val steps: List<String>,
    val linkLabel: String,
    val url: String
)

private val guideItems = listOf(
    GuideItem(
        "1. Applications and admission",
        "Start with the official application process and check the application period for your qualification.",
        listOf(
            "Choose the qualification you want to apply for and check its admission requirements.",
            "Complete the online application and upload the documents requested by Unisa.",
            "Pay an application fee if the current application process requires one.",
            "Track your application and respond to an offer through the official portal."
        ),
        "Open applications",
        "https://www.unisa.ac.za/sites/corporate/default/Apply-for-admission/Undergraduate-qualifications/Apply-for-admission"
    ),
    GuideItem(
        "2. Qualifications and module choices",
        "Check the qualification rules before selecting modules.",
        listOf(
            "Confirm that you meet the qualification's admission requirements.",
            "Check prerequisites, co-requisites, credit limits and the prescribed module sequence.",
            "Use the current qualification information and student rules; do not rely only on old study plans."
        ),
        "Browse qualifications",
        "https://www.unisa.ac.za/sites/corporate/default/Apply-for-admission/Undergraduate-qualifications/Qualifications"
    ),
    GuideItem(
        "3. Registration",
        "New applicants normally register after receiving and accepting an official offer. Re-registering students must use the relevant registration period.",
        listOf(
            "Open the web registration page for your qualification level.",
            "Enter your student number and verify your contact details.",
            "Select the correct modules and semester or year period.",
            "Check the fee quotation and minimum payment required.",
            "Submit the registration and keep the confirmation."
        ),
        "Register online",
        "https://www.unisa.ac.za/sites/corporate/default/Register-to-study-through-Unisa/Undergraduate-%26-honours-qualifications/Complete-%26-submit-your-registration"
    ),
    GuideItem(
        "4. Study fees and payments",
        "Use only the payment methods and banking details published by Unisa.",
        listOf(
            "Check your student account and obtain a current fee quotation.",
            "Confirm the amount and payment deadline for your registration.",
            "Use an official Unisa payment method and the correct payment reference.",
            "Keep your proof of payment and check that the payment reflects on your account."
        ),
        "Fees and payment information",
        "https://www.unisa.ac.za/sites/corporate/default/Paying-for-Studies"
    ),
    GuideItem(
        "5. myUnisa and myLife",
        "myUnisa is the student portal. It provides access to myModules learning sites and myAdmin administrative services.",
        listOf(
            "Claim your myUnisa login using the official student login process.",
            "Activate your free myLife student email account.",
            "Check myLife regularly because Unisa uses it for official correspondence.",
            "Use myModules for learning activities and myAdmin for administrative tasks."
        ),
        "Open myUnisa",
        "https://my.unisa.ac.za/"
    ),
    GuideItem(
        "6. Study materials",
        "Your registered module sites provide digital learning resources and announcements.",
        listOf(
            "Sign in to myUnisa and open myModules.",
            "Select the correct module site for the current semester or year.",
            "Check announcements, learning units, tutorial letters and prescribed resources.",
            "Download important files and keep a copy for offline study."
        ),
        "Online learning support",
        "https://www.unisa.ac.za/sites/myunisa/default/Study-%40-Unisa/Online-learning"
    ),
    GuideItem(
        "7. Assignments and submission",
        "Follow the assessment instructions and due dates for each module. Submission requirements can differ by module.",
        listOf(
            "Read the tutorial letter and the assignment instructions carefully.",
            "Prepare the correct file and check the file format and size before uploading.",
            "Submit through the official myUnisa assignment tool before the deadline.",
            "Confirm that the status says the assignment was received and save the receipt or reference number.",
            "Keep your own copy. Do not submit the same assignment through multiple channels."
        ),
        "Assignment instructions",
        "https://www.unisa.ac.za/sites/myunisa/default/Assignments-%26-Examination/Assignments"
    ),
    GuideItem(
        "8. Examinations",
        "Check the current examination timetable, assessment format and instructions published for your modules.",
        listOf(
            "Read all examination announcements on myUnisa and myLife.",
            "Check the timetable and confirm the date, time and assessment format.",
            "Read the technical and invigilation requirements before an online examination.",
            "Contact Unisa through its official channels if your examination information is missing."
        ),
        "Examinations information",
        "https://www.unisa.ac.za/sites/myunisa/default/Assignments-%26-Examination/Examinations/Examination-dates-and-timetables"
    ),
    GuideItem(
        "9. Results and academic records",
        "Use the official student portal to view results and academic information.",
        listOf(
            "Sign in to myUnisa and open the myAdmin area.",
            "Select the examination results option to view published results.",
            "Read the official remark or script-purchase rules and deadlines if you need to query a result.",
            "Request an academic record through the official student administration process."
        ),
        "After the examinations",
        "https://www.unisa.ac.za/sites/myunisa/default/Assignments-%26-Examination/Examinations/Examination-results"
    ),
    GuideItem(
        "10. Student support",
        "Use official Unisa student support channels for account, registration, fee, assessment or study queries.",
        listOf(
            "Choose the support category that matches your enquiry.",
            "Include your student number when contacting Unisa, but never share your password or one-time PIN.",
            "Use your myLife email for official student correspondence where required.",
            "Keep copies of reference numbers and replies."
        ),
        "Student support and regional services",
        "https://www.unisa.ac.za/sites/myunisa/default/Learner-support-%26-regions"
    )
)

@Composable
fun StudentGuideScreen(openExternalLink: (String) -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Space.gutter, vertical = Space.md),
        verticalArrangement = Arrangement.spacedBy(Space.md)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(Navy, RoundedCornerShape(Radius.panel))
                .padding(Space.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Space.sm)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                Text(
                    "YOUR UNISA JOURNEY, MADE CLEARER",
                    color = SoftGold,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "UNISA Student Guide",
                    color = androidx.compose.ui.graphics.Color.White,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Practical starting steps and official links for the main student processes.",
                    color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.88f),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Image(
                painter = painterResource(R.drawable.smh_illustration_assignments),
                contentDescription = null,
                modifier = Modifier.size(88.dp),
                contentScale = ContentScale.Fit
            )
        }
        Text(
            "Choose a topic below. The buttons open Unisa's official website in your browser.",
            color = Muted,
            style = MaterialTheme.typography.bodySmall
        )
        guideItems.forEach { item ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Surface, RoundedCornerShape(Radius.card))
                    .border(1.dp, Hairline, RoundedCornerShape(Radius.card))
                    .padding(Space.lg),
                verticalArrangement = Arrangement.spacedBy(Space.sm)
            ) {
                Text(item.title, color = Navy, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(item.summary, color = Muted, style = MaterialTheme.typography.bodySmall)
                item.steps.forEachIndexed { index, step ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        Text("${index + 1}.", color = AccentText, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text(step, color = Ink, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(Space.xxs))
                HubButton(
                    label = item.linkLabel,
                    onClick = { openExternalLink(item.url) },
                    variant = HubButtonVariant.Secondary
                )
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .background(PaleGold, RoundedCornerShape(Radius.card))
                .padding(Space.md)
        ) {
            Text(
                "Important",
                color = AccentText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Unisa processes, dates, fees and requirements can change. Always follow the latest instructions on the official Unisa website and in your myLife email. Student Module Hub is an independent student-support app and is not an official Unisa publication.",
                color = Navy,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Spacer(Modifier.height(Space.xxl))
    }
}
