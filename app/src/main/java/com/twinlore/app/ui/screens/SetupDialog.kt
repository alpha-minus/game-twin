package com.twinlore.app.ui.screens

import android.view.KeyEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.twinlore.app.data.FocusColor
import com.twinlore.app.ui.LocalCachedFocusColor
import com.twinlore.app.ui.theme.launchButtonInk
import com.twinlore.app.ui.theme.launchColor
import com.twinlore.app.ui.theme.launchSecondary
import com.twinlore.app.ui.utils.FeedbackEvent
import com.twinlore.app.ui.utils.FeedbackManager
import com.twinlore.app.ui.utils.gamepadFocusable

@Composable
internal fun setupAccent(): Color = LocalCachedFocusColor.current?.value ?: FocusColor.SOFT_LAVENDER.color

/** A raised version of the active library palette, scoped to this dialog only. */
@Composable
internal fun SetupSurface(
    onDismiss: () -> Unit,
    wide: Boolean,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val background = colors.onBackground.copy(alpha = 0.055f).compositeOver(colors.background)
    val ink = launchColor(colors.onBackground, background)
    val secondary = launchSecondary(ink, background)
    val accent = launchColor(setupAccent(), background)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        MaterialTheme(
            colorScheme = colors.copy(
                background = background, surface = background, onSurface = ink, onBackground = ink,
                onSurfaceVariant = secondary, primary = accent, onPrimary = launchButtonInk(accent),
            ),
        ) {
            Surface(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    .widthIn(max = if (wide) 720.dp else 424.dp).fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, ink.copy(alpha = 0.17f)),
                color = background,
                contentColor = ink,
                content = content,
            )
        }
    }
}

/** Short handheld screens put the choices beside the explanation. Large text can still scroll. */
@Composable
internal fun SetupDialog(
    title: String,
    description: String,
    onDismiss: () -> Unit,
    symbol: @Composable () -> Unit,
    actions: @Composable ColumnScope.() -> Unit,
) {
    val config = LocalConfiguration.current
    val split = config.screenWidthDp >= 600 && config.screenWidthDp > config.screenHeightDp
    SetupSurface(onDismiss, wide = split) {
        val intro: @Composable (Modifier) -> Unit = { modifier ->
            Column(
                modifier = modifier,
                horizontalAlignment = if (split) Alignment.Start else Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val align = if (split) TextAlign.Start else TextAlign.Center
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) { symbol() }
                Text(title, modifier = Modifier.semantics { heading() }, textAlign = align,
                    style = MaterialTheme.typography.titleLarge)
                Text(description, textAlign = align, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val layout = Modifier.verticalScroll(rememberScrollState()).padding(
            horizontal = if (config.screenWidthDp < 400) 16.dp else 24.dp,
            vertical = if (config.screenHeightDp < 360) 14.dp else 22.dp,
        )
        if (split) {
            Row(layout, verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                intro(Modifier.weight(1f))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp), content = actions)
            }
        } else {
            Column(layout, horizontalAlignment = Alignment.CenterHorizontally) {
                intro(Modifier.fillMaxWidth())
                Spacer(Modifier.height(16.dp))
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp), content = actions)
            }
        }
    }
}

internal enum class SetupStyle { Primary, Outline, Quiet }

/** Keep the focus ring outside the fill so selection and action priority remain independent. */
@Composable
internal fun SetupAction(
    label: String,
    onClick: () -> Unit,
    style: SetupStyle,
    modifier: Modifier = Modifier.fillMaxWidth(),
    icon: ImageVector? = null,
    focusColor: Color = setupAccent(),
    initialFocus: Boolean = false,
    detecting: Boolean = false,
) {
    val palette = MaterialTheme.colorScheme
    val ink = launchColor(palette.onBackground, palette.background)
    val accent = launchColor(focusColor.takeIf { it != Color.Unspecified } ?: ink, palette.background, 3f)
    val primary = style == SetupStyle.Primary
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val requester = remember { FocusRequester() }
    val view = LocalView.current
    LaunchedEffect(initialFocus) {
        // The lazy launcher grid may attach its focus node a few frames after composition.
        if (initialFocus) repeat(10) {
            withFrameNanos { }
            try {
                requester.requestFocus()
                return@LaunchedEffect
            } catch (_: IllegalStateException) {
                // Retry only while the action is mounted.
            }
        }
    }
    var heldKey by remember { mutableIntStateOf(KeyEvent.KEYCODE_UNKNOWN) }
    LaunchedEffect(focused) {
        if (!focused) heldKey = KeyEvent.KEYCODE_UNKNOWN
    }
    val activate = {
        FeedbackManager.play(view, FeedbackEvent.CONFIRM)
        onClick()
    }
    OutlinedButton(
        onClick = activate,
        interactionSource = interaction,
        modifier = modifier.focusRequester(requester).gamepadFocusable()
            .onPreviewKeyEvent { event ->
                val key = event.nativeKeyEvent
                when (key.keyCode) {
                    KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER,
                    KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_SPACE -> {
                        // Never carry a release from the previous dialog into this action.
                        if (key.action == KeyEvent.ACTION_DOWN && key.repeatCount == 0) heldKey = key.keyCode
                        if (key.action == KeyEvent.ACTION_UP && heldKey == key.keyCode) {
                            heldKey = KeyEvent.KEYCODE_UNKNOWN
                            if (!key.isCanceled) activate()
                        }
                        true
                    }
                    else -> false
                }
            }
            .then(if (focused) Modifier.border(2.dp, ink, CircleShape) else Modifier)
            .padding(4.dp).heightIn(min = 48.dp),
        border = if (style == SetupStyle.Outline) BorderStroke(
            1.dp, launchColor(ink.copy(alpha = 0.6f), palette.background, 3f)
        ) else null,
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = when (style) {
                SetupStyle.Primary -> launchButtonInk(accent)
                SetupStyle.Outline -> ink
                SetupStyle.Quiet -> launchSecondary(ink, palette.background)
            },
            containerColor = if (primary) accent else Color.Transparent,
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        if (icon != null) {
            if (detecting) DetectionStopIcon(LocalContentColor.current, Modifier.size(20.dp), null)
            else Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(label, textAlign = TextAlign.Center)
    }
}
