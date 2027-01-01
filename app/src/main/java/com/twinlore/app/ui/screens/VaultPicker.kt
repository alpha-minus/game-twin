package com.twinlore.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.twinlore.app.ui.components.SupportChip
import com.twinlore.app.ui.theme.getFocusContainer
import com.twinlore.app.ui.utils.gamepadFocusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.twinlore.app.domain.GuideFileType
import com.twinlore.app.ui.theme.launchColor

@Composable
internal fun VaultPickerHeader(
    images: Boolean,
    empty: Boolean,
    first: FocusRequester,
    bottomBar: FocusRequester?,
    onBrowse: () -> Unit,
    onAdd: () -> Unit,
    screenshot: (() -> Unit)? = null,
) {
    val kind = if (images) "images" else "guides"
    val config = LocalConfiguration.current
    // Empty portrait pickers stack their actions, so capture fits on phones too.
    val showCapture = screenshot != null && (empty || config.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE)
    val compact = config.screenHeightDp < 400 && config.screenWidthDp >= 520
    val stacked = empty && !compact
    val actions: @Composable (Modifier) -> Unit = { button ->
        val browse: @Composable () -> Unit = {
            SetupAction("Browse $kind", onBrowse, if (empty) SetupStyle.Primary else SetupStyle.Outline,
                modifier = if (empty) button.focusRequester(first) else button,
                icon = Icons.Default.TravelExplore)
        }
        if (empty) browse()
        val addModifier = when {
            !empty -> button.focusRequester(first)
            stacked && !showCapture && bottomBar != null -> button.focusProperties { down = bottomBar }
            else -> button
        }
        SetupAction("Add file", onAdd, SetupStyle.Outline, modifier = addModifier, icon = Icons.Default.NoteAdd)
        if (showCapture && screenshot != null) {
            SetupAction(if (stacked) "Take a screenshot" else "Screenshot", screenshot, SetupStyle.Outline, modifier = button.focusProperties {
                if (empty && bottomBar != null) down = bottomBar
            }, icon = Icons.Default.PhotoCamera)
        }
        if (!empty) browse()
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (empty) {
            Text(if (images) "Add your first image" else "Add your first guide",
                modifier = Modifier.semantics { heading() }, textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleLarge)
            Text(if (images) "Find a map online or open a local image." else "Find a walkthrough online or open a local file.",
                modifier = Modifier.padding(top = 4.dp, bottom = if (compact) 6.dp else 16.dp),
                textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f))
        }
        if (stacked) {
            Column(Modifier.widthIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                actions(Modifier.fillMaxWidth())
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center) {
                val headingFits = config.screenWidthDp / config.fontScale >= if (showCapture) 710 else 530
                if (!empty && headingFits) {
                    Text("Saved $kind", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                }
                actions(Modifier.weight(1f, fill = false).focusProperties {
                    if (empty && bottomBar != null) down = bottomBar
                })
            }
        }
    }
}

@Composable
internal fun GuideTypeIcon(type: GuideFileType, accent: Color) {
    val image = when (type) {
        GuideFileType.LINK -> Icons.Default.Link
        GuideFileType.GROUP -> Icons.Default.CollectionsBookmark
        GuideFileType.PDF -> Icons.Default.PictureAsPdf
        GuideFileType.TXT -> Icons.Default.Description
        GuideFileType.WHEEL -> Icons.Default.Explore
        else -> Icons.Default.MenuBook
    }
    Icon(image, null, Modifier.size(22.dp), tint = launchColor(accent, MaterialTheme.colorScheme.background))
    Spacer(Modifier.width(10.dp))
}

@Composable
internal fun Modifier.vaultRowFocus(focused: Boolean, accent: Color): Modifier {
    val shape = RoundedCornerShape(12.dp)
    val colors = MaterialTheme.colorScheme
    val ring = launchColor(colors.onBackground, colors.background)
    return this.then(if (focused) Modifier.background(accent.copy(alpha = 0.14f), shape)
        .border(2.dp, ring, shape) else Modifier).padding(horizontal = 8.dp, vertical = 6.dp)
}

@Composable
internal fun SourcePanel(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            val side = maxWidth > maxHeight && maxWidth >= 520.dp
            val shape = RoundedCornerShape(22.dp)
            val colors = MaterialTheme.colorScheme
            Box(
                Modifier.fillMaxSize().focusProperties { canFocus = false }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClickLabel = "Dismiss",
                        onClick = onDismiss,
                    )
            )
            Surface(
                modifier = Modifier.align(if (side) Alignment.CenterEnd else Alignment.BottomCenter)
                    .padding(10.dp).widthIn(max = 420.dp).fillMaxWidth().heightIn(max = maxHeight * 0.94f),
                shape = shape,
                color = colors.surface,
                border = BorderStroke(1.dp, colors.onSurface.copy(alpha = 0.18f)),
            ) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(title, Modifier.weight(1f).padding(start = 8.dp).semantics { heading() },
                            style = MaterialTheme.typography.titleLarge)
                        IconButton(onClick = onDismiss, modifier = Modifier.gamepadFocusable()) { Icon(Icons.Default.Close, "Close") }
                    }
                    Column(Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
                }
            }
        }
    }
}

@Composable
internal fun SourceHeading(label: String) {
    Text(label, Modifier.padding(start = 10.dp, top = 8.dp, bottom = 4.dp).semantics { heading() },
        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun VaultDivider() {
    Divider(color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.10f))
}

@Composable
internal fun VaultSourceRow(
    label: AnnotatedString,
    subtitle: AnnotatedString,
    onClick: () -> Unit,
    focusColor: Color,
    externalFocusRequester: FocusRequester? = null,
    highlighted: Boolean = false,
    faviconHost: String? = null,
    fallbackIcon: ImageVector? = null,
    supportUrl: String? = null,
    onOpenSupport: (String) -> Unit = {},
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    // The panel subcomposes its children after measurement. Request focus
    // from the mounted row, when its target is attached.
    if (externalFocusRequester != null) {
        LaunchedEffect(externalFocusRequester) {
            withFrameNanos { }
            externalFocusRequester.requestFocus()
        }
    }
    val rowBg = when {
        isFocused -> focusColor.getFocusContainer()
        highlighted -> focusColor.copy(alpha = 0.10f)
        else -> Color.Transparent
    }
    // Titles always use the default theme color, including auto-detected
    // (highlighted) rows — those are signalled by the tinted background and the
    // accented game name in the subtitle, not an accent-colored title.
    val labelColor = MaterialTheme.colorScheme.onSurface
    val rowShape = RoundedCornerShape(8.dp)

    val baseModifier = Modifier.gamepadFocusable()
        .background(rowBg, rowShape)
        .then(
            if (isFocused) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, rowShape) else Modifier
        )
        .then(
            if (externalFocusRequester != null) Modifier.focusRequester(externalFocusRequester) else Modifier
        )

    DropdownMenuItem(
        modifier = baseModifier,
        interactionSource = interactionSource,
        leadingIcon = if (faviconHost != null || fallbackIcon != null) {
            {
                Box(
                    modifier = Modifier.size(36.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (faviconHost != null) {
                        com.twinlore.app.ui.components.SourceIcon(
                            host = faviconHost,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(6.dp)),
                        )
                    } else if (fallbackIcon != null) {
                        Icon(
                            imageVector = fallbackIcon,
                            contentDescription = null,
                            tint = if (highlighted && !isFocused) focusColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            }
        } else null,
        trailingIcon = if (supportUrl != null) {
            {
                SupportChip(
                    onTap = { onOpenSupport(supportUrl) },
                    contentDescription = "Support",
                )
            }
        } else null,
        text = {
            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = labelColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        onClick = onClick,
    )
}
