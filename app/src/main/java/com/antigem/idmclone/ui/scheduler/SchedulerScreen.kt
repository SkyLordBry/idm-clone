package com.antigem.idmclone.ui.scheduler

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SchedulerScreen(viewModel: SchedulerViewModel = viewModel()) {
    val schedules by viewModel.schedules.collectAsState()
    val dayLabels = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    val dayValues = 1..7

    Scaffold(
        topBar = { TopAppBar(title = { Text("Download scheduler") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { viewModel.setShowAdd(true) }) {
                Icon(Icons.Default.Add, "Add schedule")
            }
        }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)
        ) {
            items(schedules, key = { it.id }) { item ->
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (item.action == "START_ALL") "Start all downloads"
                                else "Pause all downloads"
                            )
                            Text(
                                "%02d:%02d · %s".format(
                                    item.hour, item.minute,
                                    item.days.split(',').mapNotNull { it.toIntOrNull() }
                                        .map { dayValues.elementAtOrNull(it - 1) ?: "" }
                                        .joinToString(", ")
                                ),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(checked = item.enabled, onCheckedChange = { viewModel.toggle(item) })
                        IconButton(onClick = { viewModel.delete(item) }) {
                            Icon(Icons.Default.Delete, "Delete schedule")
                        }
                    }
                }
            }
        }
    }

    if (viewModel.showAdd) {
        AlertDialog(
            onDismissRequest = { viewModel.setShowAdd(false) },
            title = { Text("New schedule") },
            text = {
                Column {
                    Row {
                        OutlinedTextField(
                            value = viewModel.hour.toString(),
                            onValueChange = { viewModel.setHour(it.toIntOrNull() ?: 0) },
                            label = { Text("Hour") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f).padding(end = 4.dp)
                        )
                        OutlinedTextField(
                            value = viewModel.minute.toString(),
                            onValueChange = { viewModel.setMinute(it.toIntOrNull() ?: 0) },
                            label = { Text("Minute") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(Modifier.padding(top = 8.dp)) {
                        dayLabels.forEachIndexed { index, label ->
                            val value = index + 1
                            Checkbox(
                                checked = value in viewModel.selectedDays(),
                                onCheckedChange = { viewModel.toggleDay(value) }
                            )
                            Text(label, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Row {
                        FilterChip(
                            selected = viewModel.action == "START_ALL",
                            onClick = { viewModel.setAction("START_ALL") },
                            label = { Text("Start all") }
                        )
                        FilterChip(
                            selected = viewModel.action == "PAUSE_ALL",
                            onClick = { viewModel.setAction("PAUSE_ALL") },
                            label = { Text("Pause all") },
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.add() }) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.setShowAdd(false) }) { Text("Cancel") }
            }
        )
    }
}
