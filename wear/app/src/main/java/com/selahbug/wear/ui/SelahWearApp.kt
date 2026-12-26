package com.selahbug.wear.ui

import android.widget.EditText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.foundation.rotary.RotaryScrollableDefaults
import androidx.wear.compose.foundation.rotary.rotaryScrollable
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CompactChip
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.dialog.Alert
import com.selahbug.shared.NapPredictor
import com.selahbug.shared.TimeFormat
import com.selahbug.wear.SelahViewModel

@Composable
fun SelahWearApp(viewModel: SelahViewModel) {
    val ui by viewModel.ui.collectAsState()
    val homeListState = rememberScalingLazyListState()
    val settingsListState = rememberScalingLazyListState()
    val showHome = !ui.confirmCancel && ui.pendingDeleteStart == null && !ui.showSettings
    val showSettings = !ui.confirmCancel && ui.pendingDeleteStart == null && ui.showSettings

    Scaffold(
        timeText = { TimeText() },
        positionIndicator = {
            when {
                showSettings -> PositionIndicator(scalingLazyListState = settingsListState)
                showHome -> PositionIndicator(scalingLazyListState = homeListState)
            }
        }
    ) {
        when {
            ui.confirmCancel -> ConfirmAlert(
                title = "Cancel sleep?",
                body = "This timer will be discarded and awake time stays as it was.",
                onConfirm = viewModel::confirmCancel,
                onCancel = viewModel::dismissCancel
            )
            ui.pendingDeleteStart != null -> ConfirmAlert(
                title = "Delete sleep?",
                body = "This session will be removed and nap timing recalculated.",
                onConfirm = viewModel::confirmDelete,
                onCancel = viewModel::dismissDelete
            )
            ui.showSettings -> SettingsScreen(ui.settingsUrl, viewModel, settingsListState)
            else -> HomeScreen(viewModel, homeListState)
        }
    }
}

@Composable
private fun rememberRotaryFocusRequester(active: Boolean = true): FocusRequester {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(active) {
        if (active) focusRequester.requestFocus()
    }
    return focusRequester
}

@Composable
private fun Modifier.crownScrollable(
    state: ScalingLazyListState,
    focusRequester: FocusRequester
): Modifier = rotaryScrollable(
    behavior = RotaryScrollableDefaults.behavior(scrollableState = state),
    focusRequester = focusRequester
)

@Composable
private fun HomeScreen(viewModel: SelahViewModel, listState: ScalingLazyListState) {
    val ui by viewModel.ui.collectAsState()
    val state = ui.state
    val sleeping = state.currentSleepStart != null
    val prediction = NapPredictor.predict(state, ui.nowMs)
    val recent = state.sleeps().filter { it.end != null }.sortedByDescending { it.end }
    val focusRequester = rememberRotaryFocusRequester()

    ScalingLazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .crownScrollable(listState, focusRequester),
        state = listState,
        contentPadding = PaddingValues(top = 28.dp, bottom = 32.dp, start = 10.dp, end = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Text("Selah Bug", style = MaterialTheme.typography.title3, color = Rose)
        }
        if (sleeping) {
            val start = state.currentSleepStart!!
            item { Text("Sleeping", style = MaterialTheme.typography.caption1, color = RoseMid) }
            item {
                Text(
                    TimeFormat.clock(ui.nowMs - start),
                    style = MaterialTheme.typography.display3,
                    textAlign = TextAlign.Center
                )
            }
            item { Text("Started ${TimeFormat.timeOfDay(start)}", style = MaterialTheme.typography.caption2) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(-5, -10, -15, 5).forEach { delta ->
                        CompactChip(
                            onClick = { viewModel.adjustStart(delta) },
                            label = { Text(if (delta < 0) "${delta}m" else "+${delta}m") },
                            colors = ChipDefaults.secondaryChipColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            item {
                Button(
                    onClick = viewModel::endSleep,
                    colors = ButtonDefaults.primaryButtonColors(backgroundColor = RoseDeep),
                    modifier = Modifier.fillMaxWidth(0.9f)
                ) { Text("End Sleep") }
            }
            item {
                CompactChip(
                    onClick = viewModel::requestCancel,
                    label = { Text("Cancel") },
                    colors = ChipDefaults.secondaryChipColors()
                )
            }
        } else {
            val lastWake = prediction.lastWake
            val awakeMs = if (lastWake != null) ui.nowMs - lastWake else 0L
            item { Text("Awake", style = MaterialTheme.typography.caption1, color = Rose) }
            item {
                Text(
                    if (lastWake != null) TimeFormat.durationMs(awakeMs) else "—",
                    style = MaterialTheme.typography.display3
                )
            }
            item {
                val next = prediction.nextNapAt
                val label = when {
                    next == null -> "Next Nap: log a sleep"
                    next > ui.nowMs -> "Next Nap ${TimeFormat.timeOfDay(next)}"
                    else -> "Next Nap: ready now"
                }
                Text(label, style = MaterialTheme.typography.body2, textAlign = TextAlign.Center)
            }
            item {
                Text(
                    "Wake window ${prediction.wakeWindowMin}m • ${if (prediction.mode == "manual") "Manual" else "Auto"}",
                    style = MaterialTheme.typography.caption2
                )
            }
            item {
                Button(
                    onClick = viewModel::startSleep,
                    colors = ButtonDefaults.primaryButtonColors(backgroundColor = RoseDark),
                    modifier = Modifier.fillMaxWidth(0.9f)
                ) { Text("Start Sleep") }
            }
        }
        item {
            Chip(
                onClick = viewModel::syncNow,
                label = { Text(if (ui.syncing) "Syncing…" else "Sync") },
                secondaryLabel = { Text(ui.syncMessage) },
                colors = ChipDefaults.secondaryChipColors(),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item { Text("Recent sleeps", style = MaterialTheme.typography.caption1, modifier = Modifier.padding(top = 6.dp)) }
        if (recent.isEmpty()) {
            item { Text("No sleeps yet", style = MaterialTheme.typography.caption2) }
        }
        items(recent.take(12), key = { it.start }) { session ->
            val end = session.end ?: return@items
            Chip(
                onClick = { viewModel.requestDelete(session.start) },
                label = { Text("${TimeFormat.timeOfDay(session.start)} – ${TimeFormat.timeOfDay(end)}") },
                secondaryLabel = { Text("${TimeFormat.durationMin(session.durationMin ?: 0)}  • tap to delete") },
                colors = ChipDefaults.secondaryChipColors(),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            CompactChip(
                onClick = viewModel::openSettings,
                label = { Text("Settings") },
                colors = ChipDefaults.secondaryChipColors()
            )
        }
    }
}

@Composable
private fun SettingsScreen(url: String, viewModel: SelahViewModel, listState: ScalingLazyListState) {
    val focusRequester = rememberRotaryFocusRequester()
    ScalingLazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .crownScrollable(listState, focusRequester),
        state = listState,
        contentPadding = PaddingValues(top = 32.dp, bottom = 28.dp, start = 12.dp, end = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item { Text("Settings", style = MaterialTheme.typography.title3, color = Rose) }
        item {
            Text(
                "Sync URL is stored only on this watch.",
                style = MaterialTheme.typography.caption2,
                textAlign = TextAlign.Center
            )
        }
        item {
            AndroidView(
                modifier = Modifier.fillMaxWidth(),
                factory = { context ->
                    EditText(context).apply {
                        setText(url)
                        setTextColor(android.graphics.Color.WHITE)
                        setHintTextColor(Rose.toArgb())
                        hint = "Sync URL"
                        textSize = 11f
                        setSingleLine(false)
                        maxLines = 4
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    }
                },
                update = { edit ->
                    if (edit.text.toString() != url && !edit.isFocused) {
                        edit.setText(url)
                    }
                    edit.setOnFocusChangeListener { _, _ ->
                        viewModel.onSettingsUrl(edit.text.toString())
                    }
                    viewModel.onSettingsUrl(edit.text.toString())
                }
            )
        }
        item {
            androidx.wear.compose.material.OutlinedButton(onClick = viewModel::closeSettings) {
                Text("Back")
            }
        }
        item {
            Button(onClick = viewModel::saveSettings, modifier = Modifier.fillMaxWidth(0.85f)) {
                Text("Save & Sync")
            }
        }
    }
}

@Composable
private fun ConfirmAlert(title: String, body: String, onConfirm: () -> Unit, onCancel: () -> Unit) {
    Alert(
        title = { Text(title, textAlign = TextAlign.Center) },
        negativeButton = {
            Button(onClick = onCancel, colors = ButtonDefaults.secondaryButtonColors()) { Text("No") }
        },
        positiveButton = {
            Button(onClick = onConfirm) { Text("Yes") }
        }
    ) {
        Text(body, textAlign = TextAlign.Center, style = MaterialTheme.typography.body2)
    }
}
