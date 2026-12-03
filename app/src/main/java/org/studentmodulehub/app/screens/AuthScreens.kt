package org.studentmodulehub.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.launch

/** Four-colour Google mark used on every Google authentication action. */
@Composable
private fun GoogleMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(23.dp)) {
        val stroke = size.minDimension * 0.18f
        val inset = stroke / 2f
        val diameter = size.minDimension - stroke
        val arcSize = Size(diameter, diameter)
        val topLeft = Offset(inset, inset)
        drawArc(Color(0xFFEA4335), -135f, 90f, false, topLeft, arcSize, style = Stroke(stroke))
        drawArc(Color(0xFFFBBC05), 135f, 90f, false, topLeft, arcSize, style = Stroke(stroke))
        drawArc(Color(0xFF34A853), 45f, 90f, false, topLeft, arcSize, style = Stroke(stroke))
        drawArc(Color(0xFF4285F4), -45f, 90f, false, topLeft, arcSize, style = Stroke(stroke))
        drawLine(
            Color(0xFF4285F4),
            Offset(size.width * 0.49f, size.height * 0.5f),
            Offset(size.width * 0.96f, size.height * 0.5f),
            strokeWidth = stroke
        )
    }
}

/** Google-branded action while retaining the app's existing sign-in flow. */
@Composable
private fun GoogleSignInButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean,
    dark: Boolean = false
) {
    val shape = RoundedCornerShape(Radius.small)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = TouchTarget)
            .clip(shape)
            .background(if (dark) Navy.copy(alpha = 0.35f) else Surface)
            .border(BorderStroke(1.dp, if (dark) SoftGold.copy(alpha = 0.55f) else Hairline), shape)
            .clickable(enabled = enabled, onClickLabel = label, onClick = onClick)
            .padding(horizontal = Space.lg, vertical = Space.md)
            .semantics { contentDescription = label },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        GoogleMark()
        Spacer(Modifier.width(Space.md))
        Text(
            label,
            color = if (dark) Color.White else Navy,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/**
 * 2.0 onboarding: three illustrated steps, progress dots, skip and continue.
 * Returning users never see it again (preference recorded by the caller).
 */
@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val pages = listOf(
        Triple(R.drawable.onboard_library, "Your materials in one place", "Study guides, tutorial letters, assignments and past papers — organised by module, ready when you are."),
        Triple(R.drawable.onboard_organised, "Everything has its place", "Browse folders per module, favourite what matters and pick up exactly where you left off."),
        Triple(R.drawable.onboard_support, "Support along the way", "Contact the administrator, request missing modules and read honest student reviews.")
    )
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    Column(
        Modifier
            .fillMaxSize()
            .background(Navy)
            .verticalScroll(rememberScrollState())
            .padding(Space.gutter)
    ) {
        Spacer(Modifier.height(Space.xxl))
        Brand(onDark = true)
        Spacer(Modifier.height(Space.xxl))
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxWidth()) { index ->
            val (art, title, body) = pages[index]
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    painter = painterResource(art),
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(Radius.panel)),
                    contentScale = ContentScale.Fit
                )
                Spacer(Modifier.height(Space.xxl))
                Text(
                    title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(Space.sm))
                Text(
                    body,
                    style = MaterialTheme.typography.bodyLarge,
                    color = SoftGold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = Space.sm)
                )
            }
        }
        Spacer(Modifier.height(Space.xxl))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(pages.size) { index ->
                val selected = pagerState.currentPage == index
                Box(
                    Modifier
                        .padding(horizontal = 4.dp)
                        .size(if (selected) 9.dp else 7.dp)
                        .clip(CircleShape)
                        .background(if (selected) Gold else Color.White.copy(alpha = 0.3f))
                )
            }
        }
        Spacer(Modifier.height(Space.xxl))
        HubButton(
            label = if (pagerState.currentPage == pages.size - 1) "Get started" else "Continue",
            onClick = {
                if (pagerState.currentPage == pages.size - 1) onFinish()
                else scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
            }
        )
        HubButton(
            label = "Skip introduction",
            onClick = onFinish,
            variant = HubButtonVariant.Quiet,
            modifier = Modifier.padding(top = Space.sm)
        )
        Spacer(Modifier.height(Space.lg))
        Text(
            "Learn • Access • Succeed",
            style = MaterialTheme.typography.labelSmall,
            color = SoftGold,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(Space.md))
    }
}

/** Welcome screen: the gateway to sign in and registration. */
@Composable
fun WelcomeScreen(
    busy: Boolean,
    onLogin: () -> Unit,
    onRegister: () -> Unit,
    onGoogle: () -> Unit
) {
    Box(Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(R.drawable.auth_university),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(Navy.copy(alpha = 0.90f), Navy.copy(alpha = 0.94f), Navy.copy(alpha = 0.98f))
                )
            )
        )
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Space.gutter, vertical = Space.xxl),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                "STUDENT MODULE HUB",
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.height(Space.sm))
            Box(Modifier.width(68.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Gold))
            Spacer(Modifier.height(Space.xxxl))
            Text(
                "Your studies.\nOne organised place.",
                style = MaterialTheme.typography.headlineLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(Space.md))
            Text(
                "Access your modules, study materials and student support from one simple hub.",
                style = MaterialTheme.typography.bodyLarge,
                color = SoftGold
            )
            Spacer(Modifier.height(Space.xxxl))
            HubButton(label = "Student sign in", onClick = onLogin, enabled = !busy)
            HubButton(
                label = "Create an account",
                onClick = onRegister,
                variant = HubButtonVariant.Secondary,
                enabled = !busy,
                modifier = Modifier.padding(top = Space.sm)
            )
            HubButton(
                label = "Continue with Google",
                onClick = onGoogle,
                variant = HubButtonVariant.Quiet,
                icon = Icons.Filled.Person,
                enabled = !busy,
                modifier = Modifier.padding(top = Space.sm)
            )
            Spacer(Modifier.height(Space.xl))
            Text(
                "LEARN  •  ACCESS  •  SUCCEED",
                style = MaterialTheme.typography.labelSmall,
                color = SoftGold,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun LoginScreen(
    busy: Boolean,
    onBack: () -> Unit,
    onSubmit: (String, String) -> Unit,
    onGoogle: () -> Unit,
    onForgot: () -> Unit,
    onRegister: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var validation by remember { mutableStateOf("") }
    AuthShell(
        title = "Welcome back",
        subtitle = "Sign in to continue your studies.",
        onBack = onBack,
        busy = busy,
        validation = validation
    ) {
        HubTextField(
            value = email,
            onValueChange = { email = it; validation = "" },
            label = "Email address",
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Email,
            imeAction = androidx.compose.ui.text.input.ImeAction.Next,
            enabled = !busy
        )
        HubTextField(
            value = password,
            onValueChange = { password = it; validation = "" },
            label = "Password",
            password = true,
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Password,
            imeAction = androidx.compose.ui.text.input.ImeAction.Done,
            enabled = !busy
        )
        HubButton(
            label = "Sign in",
            enabled = !busy,
            onClick = {
                validation = Validation.auth("", email, password, false)
                if (validation.isEmpty()) onSubmit(email.trim(), password)
            }
        )
        Text(
            "Forgot password?",
            style = MaterialTheme.typography.labelLarge,
            color = Blue,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .padding(top = Space.md)
                .clip(RoundedCornerShape(Radius.small))
                .clickable(onClickLabel = "Recover your password", onClick = onForgot)
                .padding(horizontal = Space.sm, vertical = Space.xs)
        )
        AuthDivider()
        GoogleSignInButton(label = "Continue with Google", onClick = onGoogle, enabled = !busy)
        AuthFooter(text = "New to Student Module Hub? ", action = "Create an account", onAction = onRegister)
    }
}

@Composable
fun RegisterScreen(
    busy: Boolean,
    onBack: () -> Unit,
    onSubmit: (String, String, String) -> Unit,
    onGoogle: () -> Unit,
    onLogin: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var validation by remember { mutableStateOf("") }
    AuthShell(
        title = "Create your account",
        subtitle = "Start your learning journey with a free student account.",
        onBack = onBack,
        busy = busy,
        validation = validation
    ) {
        HubTextField(
            value = name,
            onValueChange = { name = it; validation = "" },
            label = "Full name",
            enabled = !busy
        )
        HubTextField(
            value = email,
            onValueChange = { email = it; validation = "" },
            label = "Email address",
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Email,
            enabled = !busy
        )
        HubTextField(
            value = password,
            onValueChange = { password = it; validation = "" },
            label = "Create password",
            password = true,
            helper = "At least 8 characters.",
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Password,
            enabled = !busy
        )
        HubTextField(
            value = confirmPassword,
            onValueChange = { confirmPassword = it; validation = "" },
            label = "Confirm password",
            password = true,
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Password,
            enabled = !busy
        )
        HubButton(
            label = "Create account",
            enabled = !busy,
            onClick = {
                validation = Validation.auth(name, email, password, true, confirmPassword)
                if (validation.isEmpty()) onSubmit(name.trim(), email.trim(), password)
            }
        )
        AuthDivider()
        HubButton(label = "Continue with Google", onClick = onGoogle, variant = HubButtonVariant.Secondary, enabled = !busy)
        AuthFooter(text = "Already registered? ", action = "Sign in instead", onAction = onLogin)
    }
}

@Composable
fun ForgotScreen(busy: Boolean, onBack: () -> Unit, onSubmit: (String) -> Unit) {
    var email by remember { mutableStateOf("") }
    var validation by remember { mutableStateOf("") }
    AuthShell(
        title = "Forgot your password?",
        subtitle = "Enter your email and we will send recovery instructions.",
        onBack = onBack,
        busy = busy,
        validation = validation
    ) {
        HubTextField(
            value = email,
            onValueChange = { email = it; validation = "" },
            label = "Email address",
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Email,
            imeAction = androidx.compose.ui.text.input.ImeAction.Done,
            enabled = !busy
        )
        HubButton(
            label = "Send recovery email",
            enabled = !busy,
            onClick = {
                if (!Validation.email(email)) validation = "Enter a valid email address."
                else { validation = ""; onSubmit(email.trim()) }
            }
        )
    }
}

@Composable
fun ResetScreen(busy: Boolean, onSubmit: (String) -> Unit) {
    var pass by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var warning by remember { mutableStateOf("") }
    AuthShell(
        title = "Set a new password",
        subtitle = "Choose a new password for your account.",
        onBack = null,
        busy = busy,
        validation = warning
    ) {
        HubTextField(
            value = pass,
            onValueChange = { pass = it },
            label = "New password",
            password = true,
            helper = "At least 8 characters.",
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Password,
            enabled = !busy
        )
        HubTextField(
            value = confirm,
            onValueChange = { confirm = it },
            label = "Confirm new password",
            password = true,
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Password,
            enabled = !busy
        )
        HubButton(
            label = "Update password",
            enabled = !busy,
            onClick = {
                warning = when {
                    pass.length < 8 -> "Use at least 8 characters."
                    pass != confirm -> "The passwords do not match."
                    else -> ""
                }
                if (warning.isEmpty()) onSubmit(pass)
            }
        )
    }
}

/* ------------------------------------------------------------------------- */

@Composable
private fun AuthShell(
    title: String,
    subtitle: String,
    onBack: (() -> Unit)?,
    busy: Boolean,
    validation: String,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Box(Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(R.drawable.auth_university),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(Navy.copy(alpha = 0.94f), Navy.copy(alpha = 0.88f), Navy.copy(alpha = 0.97f))
                )
            )
        )
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(Space.gutter)
        ) {
            Spacer(Modifier.height(Space.md))
            if (onBack != null) {
                Row(
                    modifier = Modifier
                        .heightIn(min = TouchTarget)
                        .clip(RoundedCornerShape(Radius.small))
                        .clickable(onClick = onBack),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "Navigate up", tint = SoftGold, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(Space.sm))
                    Text("Back", color = SoftGold, style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.height(Space.sm))
            }
            Text(
                "STUDENT MODULE HUB",
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                "Learn • Access • Succeed",
                color = SoftGold,
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(Space.xl))
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius.panel))
                    .background(Color.White.copy(alpha = 0.98f))
                    .padding(Space.lg),
                verticalArrangement = Arrangement.spacedBy(Space.md),
                content = content
            )
            if (validation.isNotBlank()) {
                Spacer(Modifier.height(Space.sm))
                Notice(validation, error = true)
            }
            Spacer(Modifier.height(Space.lg))
        }
    }
}

@Composable
private fun AuthDivider() {
    Row(
        Modifier.fillMaxWidth().padding(vertical = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.md)
    ) {
        Box(Modifier.weight(1f).height(1.dp).background(Hairline))
        Text("OR", style = MaterialTheme.typography.labelSmall, color = Muted)
        Box(Modifier.weight(1f).height(1.dp).background(Hairline))
    }
}

@Composable
private fun AuthFooter(text: String, action: String, onAction: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = Space.sm),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Muted)
        Text(
            action,
            style = MaterialTheme.typography.labelLarge,
            color = Blue,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(Radius.small))
                .clickable(onClickLabel = action, onClick = onAction)
                .padding(horizontal = Space.xs, vertical = 3.dp)
        )
    }
}
