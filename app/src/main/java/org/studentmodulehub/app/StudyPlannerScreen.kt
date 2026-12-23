package org.studentmodulehub.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class PlannerModuleMaterials(
    val folder: DriveModuleFolder? = null,
    val documentCount: Int = 0,
    val folderCount: Int = 0,
    val status: String = "Checking the Study Library…"
)

data class PlannerTask(
    val id: String,
    val title: String,
    val moduleCode: String,
    val dueDate: String?,
    val notes: String,
    val completed: Boolean,
    val createdAt: String
)

@Composable
fun StudyPlannerScreen(
    backend: Backend,
    profile: Profile?,
    onMessage: (String) -> Unit,
    onSignIn: () -> Unit,
    onOpenFolder: (DriveModuleFolder) -> Unit,
    remindersEnabled: Boolean,
    onToggleReminders: (Boolean) -> Unit
) {
    if (profile == null) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
            Text("Sign in to use your study planner.", style = MaterialTheme.typography.titleMedium)
            HubButton(label = "Sign in", onClick = onSignIn, fullWidth = false)
        }
        return
    }

    val scope = rememberCoroutineScope()
    var tasks by remember { mutableStateOf<List<PlannerTask>>(emptyList()) }
    var moduleMaterials by remember { mutableStateOf<Map<String, PlannerModuleMaterials>>(emptyMap()) }
    var title by remember { mutableStateOf("") }
    var moduleCode by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }

    suspend fun refreshModuleMaterials(currentTasks: List<PlannerTask>) {
        val codes = currentTasks.map { it.moduleCode.trim().uppercase(java.util.Locale.ROOT).replace(Regex("[^A-Z0-9]"), "") }
            .filter { it.matches(Regex("[A-Z]{2,5}[0-9]{3,5}")) }.distinct()
        if (codes.isEmpty()) {
            moduleMaterials = emptyMap()
            return
        }
        val folders = try {
            backend.driveModuleFolders()
        } catch (_: Exception) {
            moduleMaterials = codes.associateWith { PlannerModuleMaterials(status = "Study materials are temporarily unavailable. Refresh to try again.") }
            return
        }
        val result = linkedMapOf<String, PlannerModuleMaterials>()
        for (code in codes) {
            val folder = folders.filter {
                it.name.uppercase(java.util.Locale.ROOT).replace(Regex("[^A-Z0-9]"), "").startsWith(code)
            }.sortedWith(compareBy<DriveModuleFolder> {
                if (it.name.uppercase(java.util.Locale.ROOT).replace(Regex("[^A-Z0-9]"), "") == code) 0 else 1
            }.thenBy { it.name }).firstOrNull()
            var hasMaterials = false
            if (folder != null) {
                try {
                    val contents = backend.driveFolderContents(folder.id)
                    if (contents.pdfs.isNotEmpty() || contents.folders.isNotEmpty()) {
                        result[code] = PlannerModuleMaterials(folder, contents.pdfs.size, contents.folders.size, "Available")
                        hasMaterials = true
                    }
                } catch (_: Exception) { }
            }
            if (!hasMaterials) {
                try {
                    val existing = backend.studentModuleCollectionStatus(profile.id, code)
                    if (existing == null) {
                        backend.requestStudentModuleCollection(code)
                        result[code] = PlannerModuleMaterials(folder, status = "The module collector has been quietly queued. Materials will appear here when available.")
                    } else {
                        val label = when (existing) {
                            "queued" -> "The module collector has been queued for this module."
                            "searching" -> "The collector is searching for this module's group."
                            "downloading" -> "The collector is downloading available documents."
                            "verifying" -> "Collected documents are being verified."
                            "available" -> "Materials are being indexed."
                            "not_found" -> "No matching group or material has been found yet."
                            "needs_review" -> "This module needs catalogue review."
                            "failed" -> "The last collection attempt failed."
                            else -> "Collection status: $existing"
                        }
                        result[code] = PlannerModuleMaterials(folder, status = label)
                    }
                } catch (_: Exception) {
                    result[code] = PlannerModuleMaterials(folder, status = "The Study Library could not be checked. Refresh to try again.")
                }
            }
        }
        moduleMaterials = result
    }

    fun refresh() {
        scope.launch {
            loading = true
            try {
                tasks = backend.plannerTasks(profile.id)
                refreshModuleMaterials(tasks)
                status = ""
            } catch (error: Exception) {
                status = error.message ?: "Your planner could not be loaded."
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(profile.id) { refresh() }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Space.gutter, vertical = Space.md),
        verticalArrangement = Arrangement.spacedBy(Space.md)
    ) {
        ScreenLead("Study planner", "Keep assignments, revision goals and important study dates together. Your tasks are private to your Scholentra account.")
        HubSurface {
            Row(
                Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Deadline sound reminders", style = MaterialTheme.typography.titleSmall, color = Ink)
                    Text("Daily alerts from five days before a deadline, including overdue tasks.", style = MaterialTheme.typography.bodySmall, color = Muted)
                }
                TextButton(onClick = { onToggleReminders(!remindersEnabled) }) {
                    Text(if (remindersEnabled) "Turn off" else "Enable")
                }
            }
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Add a study task", style = MaterialTheme.typography.titleMedium, color = Ink)
                OutlinedTextField(value = title, onValueChange = { title = it.take(180) }, modifier = Modifier.fillMaxWidth(), label = { Text("Task or goal") }, singleLine = true)
                OutlinedTextField(value = moduleCode, onValueChange = { moduleCode = it.take(40) }, modifier = Modifier.fillMaxWidth(), label = { Text("Module code (optional)") }, singleLine = true)
                OutlinedTextField(value = dueDate, onValueChange = { dueDate = it.take(10) }, modifier = Modifier.fillMaxWidth(), label = { Text("Due date (YYYY-MM-DD)") }, singleLine = true, supportingText = { Text("Leave blank if the task has no deadline.") })
                OutlinedTextField(value = notes, onValueChange = { notes = it.take(1500) }, modifier = Modifier.fillMaxWidth(), label = { Text("Notes (optional)") }, minLines = 2)
                Button(
                    onClick = {
                        if (title.isBlank()) {
                            status = "Enter a task or goal first."
                        } else {
                            saving = true
                            scope.launch {
                                try {
                                    backend.addPlannerTask(profile.id, title, moduleCode, dueDate.ifBlank { null }, notes)
                                    title = ""; moduleCode = ""; dueDate = ""; notes = ""
                                    status = "Task saved. Its deadline countdown has started."
                                    tasks = backend.plannerTasks(profile.id)
                                    refreshModuleMaterials(tasks)
                                } catch (error: Exception) {
                                    status = error.message ?: "The task could not be saved."
                                } finally { saving = false }
                            }
                        }
                    },
                    enabled = !saving && title.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (saving) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.height(18.dp))
                    else Text("Save task")
                }
                if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall, color = Muted)
            }
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Your tasks", style = MaterialTheme.typography.titleLarge, color = Ink, modifier = Modifier.weight(1f))
            TextButton(onClick = { refresh() }) { Text("Refresh") }
        }
        val plannerModuleCodes = tasks.map { it.moduleCode.trim().uppercase(java.util.Locale.ROOT).replace(Regex("[^A-Z0-9]"), "") }
            .filter { it.matches(Regex("[A-Z]{2,5}[0-9]{3,5}")) }.distinct()
        if (plannerModuleCodes.isNotEmpty()) {
            Text("Module materials", style = MaterialTheme.typography.titleMedium, color = Ink)
            plannerModuleCodes.forEach { code ->
                val materials = moduleMaterials[code]
                HubSurface {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(code, style = MaterialTheme.typography.titleSmall, color = Ink)
                        if (materials == null) {
                            Text("Checking the Study Library…", style = MaterialTheme.typography.bodySmall, color = Muted)
                        } else if (materials.folder != null && materials.status == "Available") {
                            Text("${materials.documentCount} documents · ${materials.folderCount} folders", style = MaterialTheme.typography.bodySmall, color = Muted)
                            TextButton(onClick = { onOpenFolder(materials.folder) }) { Text("Open module materials") }
                        } else {
                            Text(materials.status, style = MaterialTheme.typography.bodySmall, color = Muted)
                            if (materials.folder != null) {
                                TextButton(onClick = { onOpenFolder(materials.folder) }) { Text("Open module folder") }
                            }
                        }
                    }
                }
            }
        }

        if (loading) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
        } else if (tasks.isEmpty()) {
            HubSurface {
                Text("You have no study tasks yet. Add a task above to start planning.", modifier = Modifier.padding(16.dp), color = Muted)
            }
        } else {
            tasks.forEach { task ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.Top) {
                        Checkbox(
                            checked = task.completed,
                            onCheckedChange = { checked ->
                                scope.launch {
                                    try {
                                        backend.setPlannerTaskCompleted(profile.id, task.id, checked)
                                        tasks = backend.plannerTasks(profile.id)
                                    } catch (error: Exception) {
                                        onMessage(error.message ?: "The task could not be updated.")
                                    }
                                }
                            }
                        )
                        Column(Modifier.weight(1f).padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(task.title, style = MaterialTheme.typography.titleSmall, color = if (task.completed) Muted else Ink)
                            if (task.moduleCode.isNotBlank()) Text(task.moduleCode, style = MaterialTheme.typography.labelMedium, color = AccentText)
                            task.dueDate?.let { date ->
                                val countdown = runCatching { ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(date)).toInt() }.getOrNull()
                                val label = when {
                                    countdown == null -> date
                                    countdown > 1 -> "Due in $countdown days"
                                    countdown == 1 -> "Due tomorrow"
                                    countdown == 0 -> "Due today"
                                    else -> "Overdue by ${-countdown} day(s)"
                                }
                                Text("$date · $label", style = MaterialTheme.typography.bodySmall, color = if (countdown != null && countdown <= 5 && !task.completed) Danger else Muted)
                            }
                            if (task.notes.isNotBlank()) Text(task.notes, style = MaterialTheme.typography.bodySmall, color = Muted)
                        }
                        IconButton(onClick = {
                            scope.launch {
                                try {
                                    backend.deletePlannerTask(profile.id, task.id)
                                    tasks = backend.plannerTasks(profile.id)
                                    refreshModuleMaterials(tasks)
                                } catch (error: Exception) {
                                    onMessage(error.message ?: "The task could not be deleted.")
                                }
                            }
                        }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete task", tint = Danger)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(Space.xl))
        Text("Planner dates are personal reminders, not official UNISA deadlines. Always verify assignment and examination dates through your module site.", style = MaterialTheme.typography.bodySmall, color = Muted)
    }
}
