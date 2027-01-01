package com.twinlore.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp

@Composable
internal fun DetectionStopIcon(
    color: Color,
    modifier: Modifier,
    description: String? = "Cancel detection",
) {
    Box(
        modifier.background(color.copy(alpha = 0.13f), CircleShape)
            .clearAndSetSemantics { if (description != null) contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(Modifier.fillMaxSize(), color = color, strokeWidth = 2.dp)
        Box(Modifier.fillMaxSize(0.35f).background(color, RoundedCornerShape(2.dp)))
    }
}
