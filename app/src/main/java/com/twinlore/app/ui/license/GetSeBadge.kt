package com.twinlore.app.ui.license

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The parent supplies the touch and controller behavior for each screen. */
@Composable
internal fun GetSeBadge() {
    val shape = RoundedCornerShape(7.dp)
    Text(
        text = "✦ Get SE",
        color = Color(0xFFFFDF91),
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
        modifier = Modifier
            .semantics { contentDescription = "Get Special Edition" }
            .background(Color(0xFF302317), shape)
            .border(1.dp, Color(0xFFCB9948), shape)
            .padding(horizontal = 7.dp, vertical = 4.dp),
    )
}
