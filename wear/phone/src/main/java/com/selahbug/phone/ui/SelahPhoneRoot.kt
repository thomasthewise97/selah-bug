package com.selahbug.phone.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selahbug.phone.BuildConfig
import com.selahbug.phone.PhoneUiState
import com.selahbug.phone.PhoneViewModel
import com.selahbug.shared.SleepSession
import com.selahbug.shared.SleepType
import com.selahbug.shared.TimeFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

@Composable
fun SelahPhoneRoot(viewModel: PhoneViewModel) {
    val ui by viewModel.ui.collectAsState()
    Scaffold(
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                NavigationBarItem(selected = ui.tab == "home", onClick = { viewModel.setTab("home") }, icon = { Text("🏠") }, label = { Text("Home") })
                NavigationBarItem(selected = ui.tab == "history", onClick = { viewModel.setTab("history") }, icon = { Text("📋") }, label = { Text("History") })
                NavigationBarItem(selected = ui.tab == "settings", onClick = { viewModel.setTab("settings") }, icon = { Text("⚙️") }, label = { Text("Settings") })
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            when (ui.tab) {
                "history" -> HistoryScreen(ui, viewModel)
                "settings" -> SettingsScreen(ui, viewModel)
                else -> HomeScreen(ui, viewModel)
            }
        }
    }

    if (ui.confirmCancel) {
        AlertDialog(
            onDismissRequest = viewModel::dismissCancel,
            title = { Text("Cancel sleep timer?") },
            text = { Text("It will be discarded and not saved, so awake time stays as it was.") },
            confirmButton = { TextButton(onClick = viewModel::confirmCancel) { Text("Cancel timer") } },
            dismissButton = { TextButton(onClick = viewModel::dismissCancel) { Text("Keep") } }
        )
    }
    ui.pendingDeleteStart?.let {
        AlertDialog(
            onDismissRequest = viewModel::dismissDelete,
            title = { Text("Delete this sleep session?") },
            text = { Text("Awake time and stats will be recalculated.") },
            confirmButton = { TextButton(onClick = viewModel::confirmDelete) { Text("Delete") } },
            dismissButton = { TextButton(onClick = viewModel::dismissDelete) { Text("Keep") } }
        )
    }
    ui.editingStart?.let { start ->
        val session = ui.state.sleeps().firstOrNull { it.start == start }
        if (session?.end != null) {
            EditSleepDialog(session, viewModel)
        }
    }
    if (ui.showActiveEditor && ui.state.currentSleepStart != null) {
        ActiveSleepEditorDialog(ui, viewModel)
    }
}

@Composable
private fun HomeScreen(ui: PhoneUiState, viewModel: PhoneViewModel) {
    val state = ui.state
    val sleeping = state.currentSleepStart != null
    val prediction = viewModel.prediction()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(
            Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(Rose, RoseDark)))
                .padding(20.dp)
        ) {
            Column {
                Text("Selah Bug", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Text(state.name, color = Color.White.copy(alpha = 0.9f), fontSize = 16.sp)
            }
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (ui.updateAvailable && !ui.updateDismissed) {
                UpdateBanner(ui, viewModel)
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("SLEEP STATUS", color = selahMuted(), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(if (sleeping) "Sleeping" else "Awake", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Accent)
                    if (!sleeping) {
                        val lastWake = prediction.lastWake
                        Text(
                            if (lastWake != null) "Awake ${TimeFormat.durationMs(ui.nowMs - lastWake)}" else "Awake time —",
                            color = selahMuted()
                        )
                    }
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = selahSuggestionBg()), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("SweetSpot (next sleep)", fontWeight = FontWeight.Bold, color = selahSuggestionTitle())
                    val next = prediction.nextNapAt
                    val text = when {
                        sleeping -> "Currently sleeping"
                        next == null -> "Log sleep to see"
                        next > ui.nowMs -> {
                            val mins = ((next - ui.nowMs + 59999) / 60000).toInt()
                            "in ${TimeFormat.durationMin(mins)} (${TimeFormat.timeOfDay(next)})"
                        }
                        else -> "Ready now (wake window exceeded)"
                    }
                    Text(text, fontSize = 18.sp)
                    Text(
                        "Wake window: ${prediction.wakeWindowMin} min • ${if (prediction.mode == "manual") "Manual" else "Auto"}",
                        color = selahMuted(),
                        fontSize = 13.sp
                    )
                    Text(ui.syncMessage, color = selahMuted(), fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }

            if (!sleeping) {
                Button(
                    onClick = viewModel::startSleep,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RoseDark)
                ) { Text("😴 Start Sleep", fontSize = 18.sp) }
            } else {
                val start = state.currentSleepStart!!
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(RoseMid, RoseDeep)), RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("😴 Sleeping", color = Color.White, fontWeight = FontWeight.Bold)
                    Text(TimeFormat.clock(ui.nowMs - start), color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Bold)
                    Text("Started at ${TimeFormat.timeOfDay(start)}", color = Color.White)
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = viewModel::endSleep,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = RoseDeep),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("☀️ End Sleep") }
                    Spacer(Modifier.height(10.dp))
                    Text("Edit start time", color = Color.White, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(-15, -10, -5, 5).forEach { delta ->
                            OutlinedButton(
                                onClick = { viewModel.adjustStart(delta) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                            ) { Text(if (delta < 0) "−${-delta}m" else "+${delta}m", fontSize = 12.sp) }
                        }
                    }
                    Text(
                        "Edit",
                        color = Color.White,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .clickable { viewModel.toggleStartEditor() }
                    )
                    if (ui.showStartEditor) {
                        StartEditor(start, viewModel)
                    }
                    TextButton(onClick = viewModel::openActiveSleepEditor) {
                        Text("Edit sleep details", color = Color.White)
                    }
                    TextButton(onClick = viewModel::requestCancel) {
                        Text("✕ Cancel timer (started by mistake)", color = Color.White)
                    }
                }
            }

            Button(
                onClick = viewModel::syncNow,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Accent)
            ) { Text(if (ui.syncing) "Syncing…" else "Sync Now") }
        }
    }
}

@Composable
private fun StartEditor(currentStart: Long, viewModel: PhoneViewModel) {
    val context = LocalContext.current
    var picked by remember(currentStart) { mutableStateOf(currentStart) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(TimeFormat.dateTime(picked), color = Color.White, modifier = Modifier.padding(vertical = 6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    val cal = Calendar.getInstance().apply { timeInMillis = picked }
                    DatePickerDialog(
                        context,
                        { _, y, m, d ->
                            cal.set(Calendar.YEAR, y)
                            cal.set(Calendar.MONTH, m)
                            cal.set(Calendar.DAY_OF_MONTH, d)
                            TimePickerDialog(
                                context,
                                { _, h, min ->
                                    cal.set(Calendar.HOUR_OF_DAY, h)
                                    cal.set(Calendar.MINUTE, min)
                                    cal.set(Calendar.SECOND, 0)
                                    picked = cal.timeInMillis
                                },
                                cal.get(Calendar.HOUR_OF_DAY),
                                cal.get(Calendar.MINUTE),
                                false
                            ).show()
                        },
                        cal.get(Calendar.YEAR),
                        cal.get(Calendar.MONTH),
                        cal.get(Calendar.DAY_OF_MONTH)
                    ).show()
                },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
            ) { Text("Pick date/time") }
            Button(
                onClick = { viewModel.setStart(picked) },
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = RoseDeep)
            ) { Text("Set") }
        }
    }
}

@Composable
private fun HistoryScreen(ui: PhoneUiState, viewModel: PhoneViewModel) {
    val sleeps = ui.state.sleeps().filter { it.end != null }.sortedByDescending { it.end }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("History", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Accent)
        Spacer(Modifier.height(12.dp))
        if (sleeps.isEmpty()) {
            Text("No activity yet. Start tracking!", color = selahMuted())
        }
        sleeps.forEach { session ->
            val end = session.end ?: return@forEach
            Card(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    Modifier.padding(12.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Slept ${TimeFormat.durationMin(session.durationMin ?: 0)}", fontWeight = FontWeight.Bold)
                        Text(
                            "${TimeFormat.timeOfDay(session.start)} – ${TimeFormat.timeOfDay(end)}",
                            color = selahMuted(),
                            fontSize = 13.sp
                        )
                        Text(TimeFormat.dateTime(end), color = selahMuted(), fontSize = 12.sp)
                    }
                    TextButton(onClick = { viewModel.beginEdit(session.start) }) { Text("Edit") }
                    TextButton(onClick = { viewModel.requestDelete(session.start) }) { Text("Delete") }
                }
            }
        }
    }
}

@Composable
private fun EditSleepDialog(session: SleepSession, viewModel: PhoneViewModel) {
    val context = LocalContext.current
    var start by remember { mutableStateOf(session.start) }
    var end by remember { mutableStateOf(session.end ?: session.start) }

    fun pick(initial: Long, onPicked: (Long) -> Unit) {
        val cal = Calendar.getInstance().apply { timeInMillis = initial }
        DatePickerDialog(
            context,
            { _, y, m, d ->
                cal.set(Calendar.YEAR, y)
                cal.set(Calendar.MONTH, m)
                cal.set(Calendar.DAY_OF_MONTH, d)
                TimePickerDialog(
                    context,
                    { _, h, min ->
                        cal.set(Calendar.HOUR_OF_DAY, h)
                        cal.set(Calendar.MINUTE, min)
                        cal.set(Calendar.SECOND, 0)
                        onPicked(cal.timeInMillis)
                    },
                    cal.get(Calendar.HOUR_OF_DAY),
                    cal.get(Calendar.MINUTE),
                    false
                ).show()
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    AlertDialog(
        onDismissRequest = viewModel::dismissEdit,
        title = { Text("Edit sleep") },
        text = {
            Column {
                Text("Start: ${TimeFormat.dateTime(start)}")
                TextButton(onClick = { pick(start) { start = it } }) { Text("Change start") }
                Text("End: ${TimeFormat.dateTime(end)}")
                TextButton(onClick = { pick(end) { end = it } }) { Text("Change end") }
            }
        },
        confirmButton = {
            TextButton(onClick = { viewModel.saveEdit(session.start, start, end) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = viewModel::dismissEdit) { Text("Cancel") } }
    )
}

@Composable
private fun ActiveSleepEditorDialog(ui: PhoneUiState, viewModel: PhoneViewModel) {
    val context = LocalContext.current
    val currentStart = ui.state.currentSleepStart ?: return
    var start by remember(currentStart) { mutableStateOf(currentStart) }
    var type by remember(ui.state.currentSleepType) { mutableStateOf(ui.state.currentSleepType) }
    var notes by remember(ui.state.currentSleepNotes) { mutableStateOf(ui.state.currentSleepNotes) }

    fun pickStart() {
        val cal = Calendar.getInstance().apply { timeInMillis = start }
        DatePickerDialog(
            context,
            { _, y, m, d ->
                cal.set(Calendar.YEAR, y)
                cal.set(Calendar.MONTH, m)
                cal.set(Calendar.DAY_OF_MONTH, d)
                TimePickerDialog(
                    context,
                    { _, h, min ->
                        cal.set(Calendar.HOUR_OF_DAY, h)
                        cal.set(Calendar.MINUTE, min)
                        cal.set(Calendar.SECOND, 0)
                        start = cal.timeInMillis
                    },
                    cal.get(Calendar.HOUR_OF_DAY),
                    cal.get(Calendar.MINUTE),
                    false
                ).show()
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    AlertDialog(
        onDismissRequest = viewModel::dismissActiveEditor,
        title = { Text("Edit active sleep") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Start: ${TimeFormat.dateTime(start)}")
                TextButton(onClick = { pickStart() }) { Text("Change start time") }
                Text("Sleep type", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = type == SleepType.NAP, onClick = { type = SleepType.NAP }, label = { Text("Nap") })
                    FilterChip(selected = type == SleepType.NIGHT, onClick = { type = SleepType.NIGHT }, label = { Text("Night") })
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { viewModel.saveActiveEdit(start, type, notes) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = viewModel::dismissActiveEditor) { Text("Cancel") } }
    )
}

@Composable
private fun SettingsScreen(ui: PhoneUiState, viewModel: PhoneViewModel) {
    val state = ui.state
    var name by remember(state.name) { mutableStateOf(state.name) }
    var birthdate by remember(state.birthdate) { mutableStateOf(state.birthdate) }
    var wakeMode by remember(state.wakeWindowMode) { mutableStateOf(state.wakeWindowMode) }
    var manualWake by remember(state.manualWakeWindow) { mutableStateOf((state.manualWakeWindow ?: state.wakeWindow).toString()) }
    var notifyLead by remember(state.notifyLeadMin) { mutableStateOf(state.notifyLeadMin.toString()) }
    var syncUrl by remember(state.syncUrl) { mutableStateOf(state.syncUrl.ifBlank { BuildConfig.SELAH_SYNC_URL }) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Settings", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Accent)
        Text("Appearance", fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = ui.themePref == "system", onClick = { viewModel.setThemePreference("system") }, label = { Text("System") })
            FilterChip(selected = ui.themePref == "light", onClick = { viewModel.setThemePreference("light") }, label = { Text("Light") })
            FilterChip(selected = ui.themePref == "dark", onClick = { viewModel.setThemePreference("dark") }, label = { Text("Dark") })
        }
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Baby name") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            value = birthdate,
            onValueChange = { birthdate = it },
            label = { Text("Birth date (YYYY-MM-DD)") },
            modifier = Modifier.fillMaxWidth()
        )
        Text("Wake window mode", fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = wakeMode == "auto", onClick = { wakeMode = "auto" }, label = { Text("Auto") })
            FilterChip(selected = wakeMode == "manual", onClick = { wakeMode = "manual" }, label = { Text("Manual") })
        }
        if (wakeMode == "manual") {
            OutlinedTextField(
                value = manualWake,
                onValueChange = { manualWake = it.filter { ch -> ch.isDigit() } },
                label = { Text("Manual wake window (minutes)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Text("Auto uses age, the last 5 days, and time of day.", color = selahMuted(), fontSize = 13.sp)
        }
        OutlinedTextField(
            value = notifyLead,
            onValueChange = { notifyLead = it.filter { ch -> ch.isDigit() } },
            label = { Text("Notify before nap (minutes)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = syncUrl,
            onValueChange = { syncUrl = it },
            label = { Text("Sync URL") },
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                viewModel.saveSettings(
                    name = name,
                    birthdate = birthdate,
                    wakeMode = wakeMode,
                    manualWake = manualWake.toIntOrNull(),
                    notifyLead = notifyLead.toIntOrNull() ?: 15,
                    syncUrl = syncUrl
                )
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Accent)
        ) { Text("Save settings") }
        OutlinedButton(onClick = viewModel::syncNow, modifier = Modifier.fillMaxWidth()) {
            Text("Sync Now")
        }
        Text(ui.syncMessage, color = selahMuted())
        Text("App version v${BuildConfig.VERSION_NAME}", fontWeight = FontWeight.Bold)
        OutlinedButton(
            onClick = { viewModel.checkForUpdates(force = true) },
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (ui.checkingUpdate) "Checking…" else "Check for updates") }
        if (ui.updateMessage.isNotBlank()) {
            Text(ui.updateMessage, color = selahMuted())
        }
        if (ui.updateAvailable) {
            UpdateBanner(ui, viewModel)
        }
        Spacer(Modifier.width(1.dp))
    }
}

@Composable
private fun UpdateBanner(ui: PhoneUiState, viewModel: PhoneViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Card(
        colors = CardDefaults.cardColors(containerColor = selahSuggestionBg()),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Update available (v${ui.updateVersion})", fontWeight = FontWeight.Bold, color = selahSuggestionTitle())
            ui.downloadProgress?.let { progress ->
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                Text("${(progress * 100).toInt()}%", color = selahMuted(), fontSize = 12.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val updater = viewModel.updater()
                        if (!updater.canInstallPackages()) {
                            context.startActivity(updater.unknownSourcesIntent())
                            viewModel.setUpdateMessage("Allow installs from Selah Bug, then tap Update again")
                            return@Button
                        }
                        scope.launch {
                            try {
                                viewModel.setDownloadProgress(0f)
                                val apk = withContext(Dispatchers.IO) {
                                    updater.downloadApk(ui.pendingApkUrl) { p ->
                                        viewModel.setDownloadProgress(p)
                                    }
                                }
                                context.startActivity(updater.installIntent(apk))
                                viewModel.setUpdateMessage("Confirm the Android update prompt")
                            } catch (_: Exception) {
                                viewModel.setUpdateMessage("Download failed")
                            } finally {
                                viewModel.setDownloadProgress(null)
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Accent)
                ) { Text("Update") }
                TextButton(onClick = viewModel::dismissUpdateBanner) { Text("Dismiss") }
            }
        }
    }
}
