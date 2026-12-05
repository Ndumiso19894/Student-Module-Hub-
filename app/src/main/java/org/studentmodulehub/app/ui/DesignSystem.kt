package org.studentmodulehub.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/* ------------------------------------------------------------------------- */
/* Buttons                                                                    */
/* ------------------------------------------------------------------------- */

enum class HubButtonVariant { Primary, Secondary, Quiet, Danger }

@Composable
fun HubButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: HubButtonVariant = HubButtonVariant.Primary,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
    fullWidth: Boolean = true
) {
    val active = enabled && !loading
    val background = when (variant) {
        HubButtonVariant.Primary -> if (active) Blue else Blue.copy(alpha = 0.45f)
        HubButtonVariant.Secondary -> Surface
        HubButtonVariant.Quiet -> Color.Transparent
        HubButtonVariant.Danger -> if (active) Danger else Danger.copy(alpha = 0.35f)
    }
    val content = when (variant) {
        HubButtonVariant.Primary -> Color.White
        HubButtonVariant.Danger -> Color.White
        HubButtonVariant.Secondary -> Ink
        HubButtonVariant.Quiet -> AccentText
    }
    val shape = RoundedCornerShape(Radius.small)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && active) 0.985f else 1f,
        animationSpec = tween(120),
        label = "hub-button-press"
    )
    Row(
        modifier = modifier
            .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier.widthIn(min = 120.dp))
            .heightIn(min = TouchTarget)
            .graphicsLayer(scaleX = pressScale, scaleY = pressScale)
            .clip(shape)
            .background(background)
            .then(
                if (variant == HubButtonVariant.Secondary)
                    Modifier.border(BorderStroke(1.dp, Hairline), shape) else Modifier
            )
            .clickable(interactionSource = interactionSource, indication = null, enabled = active, onClickLabel = label, onClick = onClick)
            .padding(horizontal = Space.lg, vertical = Space.md)
            .semantics { contentDescription = if (loading) "$label, please wait" else label },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = content)
            Spacer(Modifier.width(Space.sm))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(Space.sm))
        }
        Text(
            text = label,
            color = content,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/* ------------------------------------------------------------------------- */
/* Surfaces and cards                                                         */
/* ------------------------------------------------------------------------- */

@Composable
fun HubSurface(
    modifier: Modifier = Modifier,
    color: Color = Surface,
    border: Color? = Hairline,
    radius: androidx.compose.ui.unit.Dp = Radius.card,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(radius)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(color)
            .then(if (border != null) Modifier.border(BorderStroke(1.dp, border), shape) else Modifier)
            .then(
                if (onClick != null) Modifier.clickable(onClickLabel = onClickLabel, onClick = onClick)
                else Modifier
            )
    ) { content() }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Ink, fontWeight = FontWeight.Bold)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Muted)
        }
        if (actionLabel != null && onAction != null) {
            Text(
                actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = Blue,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(Radius.small))
                    .clickable(onClickLabel = actionLabel, onClick = onAction)
                    .padding(horizontal = Space.sm, vertical = Space.xs)
            )
        }
    }
}

@Composable
fun HubBadge(text: String, color: Color = Teal, background: Color = TealMist) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(Radius.chip))
            .background(background)
            .padding(horizontal = Space.sm, vertical = 3.dp)
    )
}

@Composable
fun HubChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) Blue else Surface
    val fg = if (selected) Color.White else Ink
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = fg,
        modifier = Modifier
            .clip(RoundedCornerShape(Radius.chip))
            .background(bg)
            .border(BorderStroke(1.dp, if (selected) Blue else Hairline), RoundedCornerShape(Radius.chip))
            .clickable(onClickLabel = text, onClick = onClick)
            .padding(horizontal = Space.md, vertical = Space.sm)
    )
}

/* ------------------------------------------------------------------------- */
/* Inputs and dropdowns                                                       */
/* ------------------------------------------------------------------------- */

@Composable
fun HubTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isError: Boolean = false,
    errorText: String? = null,
    helper: String? = null,
    password: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    singleLine: Boolean = true,
    minLines: Int = 1,
    leadingIcon: ImageVector? = null
) {
    var revealed by remember { mutableStateOf(false) }
    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            singleLine = singleLine,
            minLines = minLines,
            isError = isError,
            label = { Text(label, style = MaterialTheme.typography.bodyMedium) },
            shape = RoundedCornerShape(Radius.small),
            leadingIcon = leadingIcon?.let { { Icon(it, contentDescription = null, tint = Muted) } },
            trailingIcon = if (password) {
                {
                    IconButton(onClick = { revealed = !revealed }) {
                        Icon(
                            if (revealed) Icons.Filled.Close else Icons.Filled.Check,
                            contentDescription = if (revealed) "Hide password" else "Show password",
                            tint = Muted
                        )
                    }
                }
            } else null,
            visualTransformation = if (password && !revealed) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
            keyboardActions = KeyboardActions.Default,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Blue,
                unfocusedBorderColor = Hairline,
                errorBorderColor = Danger,
                focusedLabelColor = Blue,
                cursorColor = Blue,
                focusedContainerColor = Surface,
                unfocusedContainerColor = Surface
            )
        )
        if (isError && errorText != null) {
            Text(
                errorText,
                style = MaterialTheme.typography.bodySmall,
                color = Danger,
                modifier = Modifier.padding(start = Space.md, top = Space.xs)
            )
        } else if (helper != null) {
            Text(
                helper,
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                modifier = Modifier.padding(start = Space.md, top = Space.xs)
            )
        }
    }
}

/**
 * Tappable selector with a proper popup menu: opens on tap, closes on selection
 * or on an outside tap, shows the current value and stays inside the screen.
 */
@Composable
fun HubDropdown(
    label: String,
    value: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Radius.small))
                .background(Surface)
                .border(BorderStroke(1.dp, Hairline), RoundedCornerShape(Radius.small))
                .clickable(onClickLabel = "$label: $value", onClick = { expanded = true })
                .semantics { contentDescription = "$label: $value" }
                .padding(horizontal = Space.md, vertical = Space.sm)
        ) {
            Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Muted)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    value,
                    style = MaterialTheme.typography.titleSmall,
                    color = Ink,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = Ink, modifier = Modifier.size(20.dp))
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier
                .widthIn(min = 180.dp, max = 320.dp)
                .background(Surface)
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            option,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (option == value) Blue else Ink,
                            fontWeight = if (option == value) FontWeight.SemiBold else FontWeight.Normal
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    }
                )
            }
        }
    }
}

@Composable
fun HubSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onClear: (() -> Unit)? = null
) {
    val focus = LocalFocusManager.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.small))
            .background(Surface)
            .border(BorderStroke(1.dp, Hairline), RoundedCornerShape(Radius.small))
            .padding(horizontal = Space.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = Muted, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(Space.sm))
        androidx.compose.foundation.text.BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Ink),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(Blue),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
            modifier = Modifier
                .weight(1f)
                .padding(vertical = Space.md)
                .semantics { contentDescription = placeholder },
            decorationBox = { inner ->
                if (query.isEmpty()) {
                    Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = Muted)
                }
                inner()
            }
        )
        if (query.isNotEmpty() && onClear != null) {
            IconButton(onClick = onClear) {
                Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = Muted, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/* ------------------------------------------------------------------------- */
/* States: loading, empty, error, offline                                     */
/* ------------------------------------------------------------------------- */

enum class HubStateKind { Loading, Empty, Error, Offline }

@Composable
fun HubStatePanel(
    kind: HubStateKind,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    compact: Boolean = false
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = if (compact) Space.lg else Space.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.md)
    ) {
        if (kind == HubStateKind.Loading) {
            CircularProgressIndicator(color = Blue, strokeWidth = 2.5.dp, modifier = Modifier.size(30.dp))
        } else {
            val art = when (kind) {
                HubStateKind.Empty -> R.drawable.smh_empty_study
                HubStateKind.Offline -> R.drawable.state_offline
                else -> R.drawable.state_error
            }
            androidx.compose.foundation.Image(
                painter = painterResource(art),
                contentDescription = null,
                modifier = Modifier.size(if (compact) 84.dp else 124.dp),
                contentScale = androidx.compose.ui.layout.ContentScale.Fit
            )
        }
        Text(title, style = MaterialTheme.typography.titleMedium, color = Ink, fontWeight = FontWeight.Bold)
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
            modifier = Modifier.padding(horizontal = Space.lg),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            HubButton(label = actionLabel, onClick = onAction, variant = HubButtonVariant.Secondary, fullWidth = false)
        }
    }
}

/* ------------------------------------------------------------------------- */
/* Progress                                                                   */
/* ------------------------------------------------------------------------- */

@Composable
fun HubProgressBar(fraction: Float?, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(Radius.chip)
    Box(
        modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(shape)
            .background(NavyMist)
    ) {
        val value = fraction?.coerceIn(0f, 1f)
        if (value != null) {
            Box(
                Modifier
                    .fillMaxWidth(value)
                    .height(6.dp)
                    .clip(shape)
                    .background(BlueBright)
            )
        } else {
            Box(Modifier.fillMaxWidth(0.35f).height(6.dp).clip(shape).background(Blue))
        }
    }
}

@Composable
fun InlineProgress(visible: Boolean) {
    AnimatedVisibility(visible = visible) {
        Column {
            androidx.compose.material3.LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = Blue,
                trackColor = NavyMist
            )
        }
    }
}

@Composable
fun HubDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(Hairline))
}

@Composable
fun HubDot(color: Color = Gold, size: androidx.compose.ui.unit.Dp = 8.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color))
}

/** Standard screen title block used under the app bar. */
@Composable
fun ScreenLead(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Text(title, style = MaterialTheme.typography.headlineMedium, color = Ink)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Muted)
    }
}
