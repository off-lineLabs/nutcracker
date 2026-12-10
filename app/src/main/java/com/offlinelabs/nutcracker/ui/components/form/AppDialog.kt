package com.offlinelabs.nutcracker.ui.components.form

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.offlinelabs.nutcracker.R

/*
 * The app dialog shell (S-020): every dialog is the form-kit card (FormDialogCard: same surface,
 * 28 dp shape, title style, padding) and the same action row: dismiss as a text button on the left,
 * confirm as a filled button on the right (error colour when destructive).
 */

/**
 * Themed, drop-in replacement for Material's `AlertDialog` on the form-kit card.
 *
 * Slots keep the M3 meaning. [title] and [icon] sit in the header (title in the modal title style,
 * inherited by plain `Text`); [text] is the body in `bodyMedium`. Use [AppDialogConfirmButton] /
 * [AppDialogDismissButton] for the buttons: they are laid out dismiss left, confirm right.
 *
 * @param scrollable the body scrolls when it doesn't fit. Leave false when the body already scrolls
 *   or holds a lazy list.
 */
@Composable
fun AppAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    scrollable: Boolean = false,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true
) {
    FormDialogWindow(
        onDismissRequest = onDismissRequest,
        dismissOnClickOutside = dismissOnClickOutside,
        dismissOnBackPress = dismissOnBackPress
    ) {
        val colors = FormDefaults.colors()
        FormDialogCard(
            header = if (title != null || icon != null) {
                {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (icon != null) {
                            CompositionLocalProvider(LocalContentColor provides colors.accent) {
                                Box24 { icon() }
                            }
                            Spacer(Modifier.width(12.dp))
                        }
                        if (title != null) title()
                    }
                }
            } else {
                null
            },
            actions = { AppDialogActions(confirm = confirmButton, dismiss = dismissButton) },
            // Swallow taps on the card so they don't reach the dismiss handler.
            modifier = modifier.pointerInput(Unit) { detectTapGestures { } },
            colors = colors,
            scrollContent = scrollable
        ) {
            if (text != null) {
                CompositionLocalProvider(LocalContentColor provides colors.content) {
                    ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                        Column { text() }
                    }
                }
            }
        }
    }
}

@Composable
private fun Box24(content: @Composable () -> Unit) {
    Box(Modifier.size(FormDefaults.LeadingSize)) { content() }
}

/**
 * Simple dialog: [title], optional [icon], a body ([message] and/or [content]), a dismiss text
 * button on the left and a confirm button on the right. [destructive] paints the confirm button in
 * the error colour. The body scrolls when it doesn't fit.
 */
@Composable
fun AppDialog(
    title: String,
    onDismissRequest: () -> Unit,
    confirmText: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    dismissText: String = stringResource(R.string.cancel),
    onDismiss: () -> Unit = onDismissRequest,
    icon: ImageVector? = null,
    message: String? = null,
    confirmEnabled: Boolean = true,
    destructive: Boolean = false,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    content: (@Composable ColumnScope.() -> Unit)? = null
) {
    AppAlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        icon = icon?.let { { Icon(it, contentDescription = null) } },
        title = { Text(title) },
        text = if (message != null || content != null) {
            {
                Column {
                    if (message != null) {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyLarge,
                            color = FormDefaults.colors().contentSecondary
                        )
                    }
                    content?.invoke(this)
                }
            }
        } else {
            null
        },
        confirmButton = {
            AppDialogConfirmButton(confirmText, onConfirm, enabled = confirmEnabled, destructive = destructive)
        },
        dismissButton = { AppDialogDismissButton(onClick = onDismiss, text = dismissText) },
        scrollable = true,
        dismissOnBackPress = dismissOnBackPress,
        dismissOnClickOutside = dismissOnClickOutside
    )
}

/** Action row: [dismiss] (text button) left of [confirm] (filled), both at the right edge. */
@Composable
fun AppDialogActions(
    confirm: @Composable () -> Unit,
    dismiss: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.End
    ) {
        if (dismiss != null) {
            dismiss()
            Spacer(Modifier.width(if (FormDefaults.isCompactWidth) 4.dp else 8.dp))
        }
        confirm()
    }
}

/** Filled confirm button; [destructive] uses the error role (see ConfirmDeleteDialog). */
@Composable
fun AppDialogConfirmButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    destructive: Boolean = false,
    leadingIcon: ImageVector? = null
) {
    val colors = FormDefaults.colors()
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        contentPadding = if (FormDefaults.isCompactWidth) {
            PaddingValues(horizontal = 16.dp, vertical = 8.dp)
        } else {
            ButtonDefaults.ContentPadding
        },
        colors = appDialogConfirmColors(colors, destructive)
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        // Wraps on narrow screens / large font scales; never cut the main action.
        Text(text, maxLines = 2, textAlign = TextAlign.Center)
    }
}

/** Dismiss action as a text button in the accent colour (left of the confirm button). */
@Composable
fun AppDialogDismissButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    text: String = stringResource(R.string.cancel)
) {
    TextButton(
        onClick = onClick,
        modifier = modifier,
        colors = ButtonDefaults.textButtonColors(contentColor = FormDefaults.colors().accent)
    ) {
        Text(text, maxLines = 2, textAlign = TextAlign.Center)
    }
}

/** Button colours of the confirm action: accent, or error with a readable content colour. */
@Composable
internal fun appDialogConfirmColors(colors: FormColors, destructive: Boolean): ButtonColors =
    if (destructive) {
        ButtonDefaults.buttonColors(
            containerColor = colors.error,
            contentColor = MaterialTheme.colorScheme.onError,
            disabledContainerColor = colors.content.copy(alpha = 0.12f),
            disabledContentColor = colors.content.copy(alpha = 0.38f)
        )
    } else {
        ButtonDefaults.buttonColors(
            containerColor = colors.accent,
            contentColor = colors.onAccent,
            disabledContainerColor = colors.content.copy(alpha = 0.12f),
            disabledContentColor = colors.content.copy(alpha = 0.38f)
        )
    }
