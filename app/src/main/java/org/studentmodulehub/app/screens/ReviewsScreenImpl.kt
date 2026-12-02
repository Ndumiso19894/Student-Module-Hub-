package org.studentmodulehub.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** Community reviews: read approved feedback, submit a review, moderate as admin. */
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
            try {
                reviews = backend.studentReviews()
            } catch (e: Exception) {
                notice = e.message ?: "Could not load reviews."
            } finally {
                busy = false
            }
        }
    }
    LaunchedEffect(profile.id) { refresh() }

    ScreenLead("Student reviews", "Share your experience and help improve the Student Module Hub.")
    Box(
        Modifier
            .fillMaxWidth()
            .height(150.dp)
            .padding(top = 16.dp)
            .clipPanel()
    ) {
        Image(
            painter = painterResource(R.drawable.student_community),
            contentDescription = "Students studying together in a library",
            modifier = Modifier.fillPanel(),
            contentScale = ContentScale.Crop
        )
        Box(
            Modifier.fillPanel().background(
                Brush.verticalGradient(listOf(Color.Transparent, Navy.copy(alpha = 0.88f)))
            )
        )
        Text(
            "Real feedback from the student community",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)
        )
    }
    if (notice.isNotBlank()) Notice(notice, true)

    if (profile.role != "admin") {
        Text("Your rating", style = MaterialTheme.typography.titleMedium, color = Navy, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..5).forEach { value ->
                TextButton(onClick = { rating = value }, enabled = !busy) {
                    Text(
                        if (value <= rating) "★" else "☆",
                        color = if (value <= rating) Gold else Muted,
                        style = MaterialTheme.typography.headlineSmall
                    )
                }
            }
        }
        OutlinedTextField(
            value = comment,
            onValueChange = { comment = it.take(1000) },
            label = { Text("Your review") },
            placeholder = { Text("Tell other students what you find useful…") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
            enabled = !busy
        )
        Button(
            enabled = !busy && comment.trim().length >= 5,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Blue, contentColor = Color.White),
            onClick = {
                scope.launch {
                    busy = true
                    notice = ""
                    try {
                        backend.submitStudentReview(profile.id, profile.name, rating, comment)
                        comment = ""
                        notice = "Thank you. Your review has been submitted for approval before it appears publicly."
                        reviews = backend.studentReviews()
                    } catch (e: Exception) {
                        notice = e.message ?: "Your review could not be submitted."
                    } finally {
                        busy = false
                    }
                }
            }
        ) { Text("Submit review") }
    } else {
        Text("Administrator moderation", style = MaterialTheme.typography.titleMedium, color = Navy, fontWeight = FontWeight.Bold)
        Text("Approve genuine student submissions before they appear to everyone.", color = Muted, style = MaterialTheme.typography.bodySmall)
    }

    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Blue)
    val visibleReviews = if (profile.role == "admin") reviews else reviews.filter { it.approved }
    if (visibleReviews.isEmpty() && !busy) {
        Text("No approved student reviews yet. Be the first to share useful feedback.", color = Muted)
    }
    visibleReviews.forEach { review ->
        HubSurface {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(review.displayName, color = Navy, fontWeight = FontWeight.Bold)
                    Text("★".repeat(review.rating.coerceIn(1, 5)), color = Gold)
                }
                Text(review.comment, color = Navy)
                Text(review.createdAt.take(10), color = Muted, style = MaterialTheme.typography.labelSmall)
                if (profile.role == "admin" && !review.approved) {
                    Text("Awaiting approval", color = Warning, style = MaterialTheme.typography.labelSmall)
                    Button(
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = Teal, contentColor = Color.White),
                        onClick = {
                            scope.launch {
                                busy = true
                                try {
                                    backend.moderateStudentReview(review.id, true)
                                    reviews = backend.studentReviews()
                                    notice = "Review approved."
                                } catch (e: Exception) {
                                    notice = e.message ?: "Could not approve review."
                                } finally {
                                    busy = false
                                }
                            }
                        }
                    ) { Text("Approve review") }
                }
            }
        }
    }
    Button(
        enabled = !busy,
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Navy, contentColor = Color.White),
        onClick = ::refresh
    ) { Text("Refresh reviews") }
    TextButton(enabled = !busy, onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back", color = Blue) }
}

private fun Modifier.clipPanel(): Modifier = this.then(
    androidx.compose.ui.draw.clip(androidx.compose.foundation.shape.RoundedCornerShape(Radius.panel))
)

private fun Modifier.fillPanel(): Modifier = this.then(androidx.compose.foundation.layout.fillMaxSize())
