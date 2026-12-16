package com.yakoub.smartengine.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun ImportTasksDialog(onDismiss: () -> Unit, onImport: (String) -> Unit) {
    var json by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import task JSON") },
        text = { OutlinedTextField(json, { json = it.take(250_000) }, label = { Text("Paste exported task JSON") }, modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp), minLines = 5) },
        confirmButton = { Button(onClick = { onImport(json) }, enabled = json.isNotBlank()) { Text("Import") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
