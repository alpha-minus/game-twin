package com.twinlore.app.ui.license

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.twinlore.app.data.AppIcon
import com.twinlore.app.data.license.LicenseTier

/**
 * "Support the development" prompt for unlicensed installs. Not a paywall;
 * vault functionality is free. Fired by [SupportPromptGate] at value events
 * (vault created, journey export finished), at most twice per install.
 * Also opened manually from the library top-bar emblem.
 */
@Composable
fun SupportDevDialog(
    onSupport: () -> Unit,
    onDismiss: () -> Unit,
    /** True on the second (last) automatic prompt: appends the farewell line. */
    isFinal: Boolean = false,
    /** Tapping a supporter icon previews that theme. Null hides the strip's tap affordance hosts can't serve. */
    onIconTap: ((AppIcon) -> Unit)? = null,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                .widthIn(max = 480.dp).fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            tonalElevation = 6.dp,
        ) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                // Keep both actions reachable even at large font scales on short displays.
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    Text(
                        "Enjoying Game Twin?",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                    // The perk is visual, so show it: one tile per supporter icon,
                    // tap to see everything the theme changes. Each tile carries the
                    // same tier-coloured boundary the Settings picker uses, so an
                    // edition reads as the same "metal" everywhere.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    ) {
                        AppIcon.entries
                            .filter { it.requiredTier != LicenseTier.NONE }
                            .forEach { icon ->
                                // The tile carries the Settings picker's whole boundary treatment:
                                // the tier ring AND the helping-hand badge on its top edge, so a
                                // supporter icon reads identically wherever it appears.
                                Box(modifier = Modifier.weight(1f, fill = false).padding(top = 5.dp)) {
                                    Image(
                                        painter = painterResource(icon.previewRes),
                                        contentDescription = "${icon.displayName} theme",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .border(
                                                width = 1.5.dp,
                                                color = tierLockColor(icon.requiredTier),
                                                shape = RoundedCornerShape(10.dp),
                                            )
                                            .testTag("support_dialog_icon_${icon.id}")
                                            .then(
                                                if (onIconTap != null) {
                                                    Modifier.clickable { onIconTap(icon) }
                                                } else {
                                                    Modifier
                                                },
                                            ),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .offset(y = (-5).dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(Color.Black.copy(alpha = 0.6f))
                                            .padding(3.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.VolunteerActivism,
                                            contentDescription = "Supporter theme",
                                            tint = tierLockColor(icon.requiredTier),
                                            modifier = Modifier.size(11.dp),
                                        )
                                    }
                                }
                            }
                    }
                    if (onIconTap != null) {
                        // The strip is interactive but nothing about five images says
                        // so; one quiet line makes the affordance discoverable.
                        Text(
                            "Tap a theme to preview it.",
                            modifier = Modifier.padding(bottom = 6.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        )
                    } else {
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Text(
                        style = MaterialTheme.typography.bodyMedium,
                        text = "A one-time Special Edition purchase gives Game Twin a fresh look " +
                            "and helps me keep developing it.",
                    )
                    Text(
                        "Thank you for your support! - Mert",
                        modifier = Modifier.padding(top = 6.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        fontStyle = FontStyle.Italic,
                    )
                    if (isFinal) {
                        Text(
                            "This is the last time Game Twin asks. The door stays open in Settings.",
                            modifier = Modifier
                                .padding(top = 6.dp)
                                .testTag("support_dialog_final_line"),
                            style = MaterialTheme.typography.bodyMedium,
                            fontStyle = FontStyle.Italic,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss) { Text("Later") }
                    Button(
                        onClick = onSupport,
                        modifier = Modifier.semantics { contentDescription = "Get Special Edition" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFFD477),
                            contentColor = Color(0xFF30200A),
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text("✦ Get SE", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PreviewSupportDevDialog() {
    SupportDevDialog(onSupport = {}, onDismiss = {})
}

@Preview(showBackground = true)
@Composable
private fun PreviewSupportDevDialogFinal() {
    SupportDevDialog(onSupport = {}, onDismiss = {}, isFinal = true, onIconTap = {})
}
