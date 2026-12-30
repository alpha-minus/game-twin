package com.twinlore.app.ui.screens

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

@Composable
internal fun AppTextSizeRow(percent: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("App text size", Modifier.weight(1f))
        TextButton(
            onClick = { onChange(percent - 10) },
            enabled = percent > 80,
            modifier = Modifier.semantics { contentDescription = "Decrease app text size" },
        ) { Text("−") }
        Text("$percent%")
        TextButton(
            onClick = { onChange(percent + 10) },
            enabled = percent < 130,
            modifier = Modifier.semantics { contentDescription = "Increase app text size" },
        ) { Text("+") }
    }
}
