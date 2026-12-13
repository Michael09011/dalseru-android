package io.github.michael09011.dalseru.ui

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.michael09011.dalseru.BuildConfig
import io.github.michael09011.dalseru.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AgentUiState(
    val settings: AgentSettingsUi = AgentSettingsUi(),
    val modelLabel: String = "",
    val modelDetail: String = "",
    val modelReady: Boolean = false,
    val availableModels: List<ModelUi> = emptyList(),
    val busy: Boolean = false,
    val proactive: Boolean = false,
    val memoryEnabled: Boolean = false,
    val networkAllowed: Boolean = false,
    val notificationsAllowed: Boolean = false,
    val notificationAccess: Boolean = false,
    val status: String = "",
    val messages: List<MessageUi> = emptyList(),
    val memories: List<MemoryUi> = emptyList(),
    val tasks: List<TaskUi> = emptyList(),
    val activities: List<ActivityUi> = emptyList(),
    val approvals: List<ApprovalUi> = emptyList(),
    val performance: String = "",
    val partialReply: String = "",
)
data class AgentSettingsUi(
    val appName: String = "DALSERU",
    val profileUri: String? = null,
    val personality: String = "",
    val ownerName: String = "",
    val interests: String = "",
    val quietStart: Int = 0,
    val quietEnd: Int = 7,
    val dailyLimit: Int = 4,
    val chargingOnly: Boolean = false,
    val contextTokens: Int = 1024,
    val preference: String = "CPU",
    val behavior: String = "",
    val autonomy: String = "balanced",
    val toolCalendar: Boolean = false,
    val toolNotificationRead: Boolean = false,
    val allowLowBattery: Boolean = false,
)
data class ModelUi(val id: String, val name: String, val detail: String, val installed: Boolean = false, val selected: Boolean = false, val downloadable: Boolean = false)
data class MessageUi(val role: String, val text: String)
data class MemoryUi(val id: Long, val kind: String, val text: String)
data class TaskUi(val id: Long, val text: String, val done: Boolean = false, val due: String? = null)
data class ActivityUi(val title: String, val detail: String, val time: String = "")
data class ApprovalUi(val id: String, val title: String, val detail: String)

sealed interface AgentAction {
    data class Send(val text: String) : AgentAction
    data object Cancel : AgentAction
    data class ReadAloud(val text: String) : AgentAction
    data object StopSpeaking : AgentAction
    data object VoiceInput : AgentAction
    data class EditMemory(val id: Long?, val kind: String, val text: String) : AgentAction
    data class DeleteMemory(val id: Long) : AgentAction
    data class AddTask(val text: String) : AgentAction
    data class CompleteTask(val id: Long) : AgentAction
    data object ImportModel : AgentAction
    data class DownloadModel(val id: String) : AgentAction
    data class SelectModel(val id: String) : AgentAction
    data class DeleteModel(val id: String) : AgentAction
    data object SetProfileImage : AgentAction
    data class SaveSettings(val settings: AgentSettingsUi) : AgentAction
    data class ToggleProactive(val enabled: Boolean) : AgentAction
    data class ToggleMemory(val enabled: Boolean) : AgentAction
    data class ToggleNetwork(val enabled: Boolean) : AgentAction
    data object RequestNotifications : AgentAction
    data object RequestCalendar : AgentAction
    data object NotificationAccess : AgentAction
    data object Backup : AgentAction
    data object Restore : AgentAction
    data object ClearAll : AgentAction
    data object RunCheck : AgentAction
    data class RespondApproval(val id: String, val approved: Boolean) : AgentAction
}

private val Night = darkColorScheme(
    primary = Color(0xffa4d6ba), onPrimary = Color(0xff073824), primaryContainer = Color(0xff154d37),
    onPrimaryContainer = Color(0xffbcf1d2), secondaryContainer = Color(0xff263d35),
    onSecondaryContainer = Color(0xffc5e6d6), background = Color(0xff101715),
    surface = Color(0xff141e1a), surfaceVariant = Color(0xff293631), outline = Color(0xff87978f),
)
private val Day = lightColorScheme(
    primary = Color(0xff205c42), onPrimary = Color.White, primaryContainer = Color(0xffd4efdf),
    onPrimaryContainer = Color(0xff0b3423), secondaryContainer = Color(0xffdceae1),
    onSecondaryContainer = Color(0xff17392a), background = Color(0xfff8faf7),
    surface = Color(0xfffcfdfa), surfaceVariant = Color(0xffe4ece6), outline = Color(0xff677a70),
)
private enum class Screen(val label: Int) {
    HOME(R.string.nav_home), CHAT(R.string.nav_chat), MEMORY(R.string.nav_memory),
    ACTIVITY(R.string.nav_activity), MODELS(R.string.nav_models), SETTINGS(R.string.nav_settings),
}

@Composable
fun LocalAgentApp(state: AgentUiState, onAction: (AgentAction) -> Unit) {
    var screen by rememberSaveable { mutableStateOf(Screen.HOME.name) }
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Night else Day) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.app_tagline), color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text(state.settings.appName, style = MaterialTheme.typography.headlineSmall)
                    }
                    if (state.busy) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Screen.entries.forEach { option ->
                        FilterChip(selected = screen == option.name, onClick = { screen = option.name },
                            label = { Text(stringResource(option.label)) })
                    }
                }
                if (state.status.isNotBlank()) {
                    Text(
                        state.status, color = MaterialTheme.colorScheme.onSecondaryContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .semantics { liveRegion = LiveRegionMode.Polite }
                            .padding(10.dp),
                    )
                }
                HorizontalDivider()
                Box(Modifier.weight(1f)) {
                    when (Screen.valueOf(screen)) {
                        Screen.HOME -> Home(state, onAction) { screen = it.name }
                        Screen.CHAT -> Chat(state, onAction)
                        Screen.MEMORY -> Memories(state, onAction)
                        Screen.ACTIVITY -> Activities(state, onAction)
                        Screen.MODELS -> Models(state, onAction)
                        Screen.SETTINGS -> Settings(state, onAction)
                    }
                }
            }
        }
    }
}

@Composable
private fun CardSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun ProfileIcon(uri: String?, name: String) {
    val context = LocalContext.current
    val avatar by produceState<ImageBitmap?>(null, uri) {
        value = null
        if (uri != null) {
            value = withContext(Dispatchers.IO) {
                val fileUri = Uri.parse(uri)
                if (fileUri.scheme !in listOf("content", "file")) return@withContext null
                try {
                    val resolver = context.contentResolver
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    resolver.openInputStream(fileUri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
                    var scale = 1
                    while (maxOf(bounds.outWidth, bounds.outHeight) / scale > 256) scale *= 2
                    resolver.openInputStream(fileUri)?.use {
                        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = scale })
                    }?.asImageBitmap()
                } catch (_: Exception) {
                    null
                }
            }
        }
    }
    Box(Modifier.size(62.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center) {
        val bitmap = avatar
        if (bitmap != null) Image(bitmap, contentDescription = stringResource(R.string.profile_image),
            modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Text(name.firstOrNull()?.uppercase() ?: "L", style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

private val BodyPadding = PaddingValues(16.dp)

@Composable
private fun Home(state: AgentUiState, onAction: (AgentAction) -> Unit, navigate: (Screen) -> Unit) {
    var newTask by remember { mutableStateOf("") }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = BodyPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            CardSection(stringResource(R.string.home_overview)) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    ProfileIcon(state.settings.profileUri, state.settings.appName)
                    Column {
                        Text(state.settings.appName, style = MaterialTheme.typography.titleLarge)
                        Text(if (state.proactive) stringResource(R.string.proactive_on) else stringResource(R.string.proactive_off))
                    }
                }
                Text(if (state.modelReady) state.modelLabel else stringResource(R.string.model_not_ready))
                if (state.performance.isNotBlank()) Text(state.performance, style = MaterialTheme.typography.bodySmall)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(onClick = { navigate(if (state.modelReady) Screen.CHAT else Screen.MODELS) }) {
                        Text(stringResource(if (state.modelReady) R.string.start_chat else R.string.nav_models))
                    }
                    OutlinedButton(onClick = { onAction(AgentAction.RunCheck) }, enabled = !state.busy && state.modelReady) {
                        Text(stringResource(R.string.run_check))
                    }
                }
            }
        }
        item {
            CardSection(stringResource(R.string.unfinished_tasks)) {
                if (state.tasks.none { !it.done }) Text(stringResource(R.string.empty_tasks))
                state.tasks.filterNot { it.done }.take(12).forEach { task ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(task.text)
                            task.due?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        }
                        TextButton(onClick = { onAction(AgentAction.CompleteTask(task.id)) }) {
                            Text(stringResource(R.string.task_done))
                        }
                    }
                }
                OutlinedTextField(newTask, { newTask = it.take(1000) },
                    label = { Text(stringResource(R.string.task_new)) }, modifier = Modifier.fillMaxWidth())
                TextButton(onClick = {
                    onAction(AgentAction.AddTask(newTask.trim()))
                    newTask = ""
                }, enabled = newTask.isNotBlank()) { Text(stringResource(R.string.task_add)) }
            }
        }
        item {
            CardSection(stringResource(R.string.recent_activity)) {
                if (state.activities.isEmpty()) Text(stringResource(R.string.empty_activity))
                state.activities.take(3).forEach { Text(it.title, style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }
}

@Composable
private fun Chat(state: AgentUiState, onAction: (AgentAction) -> Unit) {
    var draft by remember { mutableStateOf("") }
    val turns = if (state.partialReply.isBlank()) state.messages else state.messages + MessageUi("assistant", state.partialReply)
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        if (!state.modelReady) Text(stringResource(R.string.chat_model_required), Modifier.padding(vertical = 8.dp))
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            reverseLayout = true,
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(turns.asReversed()) { turn ->
                val mine = turn.role.equals("user", ignoreCase = true)
                Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
                    Card(Modifier.fillMaxWidth(.90f), colors = CardDefaults.cardColors(containerColor =
                        if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(if (mine) stringResource(R.string.chat_me) else state.settings.appName,
                                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(turn.text, modifier = Modifier.padding(top = 3.dp))
                            if (!mine) TextButton(onClick = { onAction(AgentAction.ReadAloud(turn.text)) }) {
                                Text(stringResource(R.string.read_aloud))
                            }
                        }
                    }
                }
            }
            if (turns.isEmpty()) item { Text(stringResource(R.string.empty_chat)) }
        }
        OutlinedTextField(
            draft, { draft = it.take(12000) }, label = { Text(stringResource(R.string.chat_input)) },
            modifier = Modifier.fillMaxWidth(), maxLines = 4,
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            if (state.busy) Button(onClick = { onAction(AgentAction.Cancel) }) {
                Text(stringResource(R.string.cancel))
            } else Button(onClick = {
                onAction(AgentAction.Send(draft.trim()))
                draft = ""
            }, enabled = draft.isNotBlank() && state.modelReady) { Text(stringResource(R.string.send)) }
            OutlinedButton(onClick = { onAction(AgentAction.VoiceInput) }, enabled = !state.busy) {
                Text(stringResource(R.string.voice_input))
            }
            TextButton(onClick = { onAction(AgentAction.StopSpeaking) }) {
                Text(stringResource(R.string.stop_speaking))
            }
        }
    }
}

@Composable
private fun Memories(state: AgentUiState, onAction: (AgentAction) -> Unit) {
    var search by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<MemoryUi?>(null) }
    var creating by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf<MemoryUi?>(null) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = BodyPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            CardSection(stringResource(R.string.nav_memory)) {
                ToggleRow(stringResource(R.string.memory_opt_in), state.memoryEnabled) { onAction(AgentAction.ToggleMemory(it)) }
                Text(stringResource(R.string.memory_info), style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(search, { search = it }, label = { Text(stringResource(R.string.search_memory)) },
                    modifier = Modifier.fillMaxWidth(), singleLine = true)
                Button(onClick = { creating = true }, enabled = state.memoryEnabled) {
                    Text(stringResource(R.string.add_memory))
                }
            }
        }
        val filtered = state.memories.filter { it.text.contains(search, ignoreCase = true) || it.kind.contains(search, ignoreCase = true) }
        if (filtered.isEmpty()) item { Text(stringResource(R.string.empty_memory)) }
        items(filtered, key = { it.id }) { memory ->
            CardSection(memory.kind) {
                Text(memory.text)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { editing = memory }, enabled = state.memoryEnabled) { Text(stringResource(R.string.edit)) }
                    TextButton(onClick = { delete = memory }) { Text(stringResource(R.string.delete)) }
                }
            }
        }
    }
    if (creating || editing != null) {
        var kind by remember(editing?.id, creating) { mutableStateOf(editing?.kind ?: "") }
        var value by remember(editing?.id, creating) { mutableStateOf(editing?.text ?: "") }
        val dismiss = { creating = false; editing = null }
        AlertDialog(onDismissRequest = dismiss, title = { Text(stringResource(R.string.memory_editor)) }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                OutlinedTextField(kind, { kind = it.take(80) }, label = { Text(stringResource(R.string.memory_kind)) }, singleLine = true)
                OutlinedTextField(value, { value = it.take(12000) }, label = { Text(stringResource(R.string.memory_text)) }, maxLines = 5)
            }
        }, confirmButton = {
            TextButton(onClick = {
                onAction(AgentAction.EditMemory(editing?.id, kind.trim(), value.trim()))
                dismiss()
            }, enabled = kind.isNotBlank() && value.isNotBlank()) { Text(stringResource(R.string.save)) }
        }, dismissButton = { TextButton(onClick = dismiss) { Text(stringResource(R.string.cancel)) } })
    }
    delete?.let { memory ->
        Confirm(R.string.delete_memory_confirm, R.string.delete_memory_body, { delete = null }) {
            onAction(AgentAction.DeleteMemory(memory.id)); delete = null
        }
    }
}

@Composable
private fun Activities(state: AgentUiState, onAction: (AgentAction) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = BodyPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(state.approvals, key = { "approval/" + it.id }) { approval ->
            CardSection(approval.title) {
                Text(approval.detail)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onAction(AgentAction.RespondApproval(approval.id, true)) }) {
                        Text(stringResource(R.string.approve_once))
                    }
                    OutlinedButton(onClick = { onAction(AgentAction.RespondApproval(approval.id, false)) }) {
                        Text(stringResource(R.string.deny))
                    }
                }
            }
        }
        if (state.activities.isEmpty()) item { Text(stringResource(R.string.empty_activity)) }
        items(state.activities) { activity ->
            CardSection(activity.title) {
                if (activity.time.isNotBlank()) Text(activity.time, style = MaterialTheme.typography.labelMedium)
                Text(activity.detail)
            }
        }
    }
}

@Composable
private fun Models(state: AgentUiState, onAction: (AgentAction) -> Unit) {
    var delete by remember { mutableStateOf<ModelUi?>(null) }
    var download by remember { mutableStateOf<ModelUi?>(null) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = BodyPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            CardSection(stringResource(R.string.local_models)) {
                Text(stringResource(R.string.model_info))
                if (state.modelDetail.isNotBlank()) Text(state.modelDetail)
                if (state.performance.isNotBlank()) Text(state.performance, style = MaterialTheme.typography.bodySmall)
                Button(onClick = { onAction(AgentAction.ImportModel) }, enabled = !state.busy) {
                    Text(stringResource(R.string.import_model))
                }
                if (state.busy) OutlinedButton(onClick = { onAction(AgentAction.Cancel) }) { Text(stringResource(R.string.cancel)) }
            }
        }
        items(state.availableModels, key = { it.id }) { model ->
            CardSection(model.name) {
                Text(model.detail)
                if (model.selected) Text(stringResource(R.string.model_selected), color = MaterialTheme.colorScheme.primary)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (model.installed && !model.selected) {
                        OutlinedButton(onClick = { onAction(AgentAction.SelectModel(model.id)) }, enabled = !state.busy) {
                            Text(stringResource(R.string.select_model))
                        }
                    }
                    if (!model.installed && model.downloadable) {
                        Button(onClick = { download = model }, enabled = !state.busy && state.networkAllowed) {
                            Text(stringResource(R.string.download_model))
                        }
                    }
                    if (model.installed) TextButton(onClick = { delete = model }, enabled = !state.busy) {
                        Text(stringResource(R.string.delete))
                    }
                }
                if (model.downloadable && !model.installed && !state.networkAllowed)
                    Text(stringResource(R.string.model_network_disabled), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    delete?.let { model ->
        Confirm(R.string.delete_model_confirm, R.string.delete_model_body, { delete = null }) {
            onAction(AgentAction.DeleteModel(model.id)); delete = null
        }
    }
    download?.let { model ->
        Confirm(R.string.download_model, R.string.download_model_body, { download = null }, R.string.download_model) {
            onAction(AgentAction.DownloadModel(model.id)); download = null
        }
    }
}

@Composable
private fun Settings(state: AgentUiState, onAction: (AgentAction) -> Unit) {
    var edited by remember(state.settings) { mutableStateOf(state.settings) }
    var showLicenses by rememberSaveable { mutableStateOf(false) }
    var deleteAll by remember { mutableStateOf(false) }
    var restore by remember { mutableStateOf(false) }
    var backup by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = BodyPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            CardSection(stringResource(R.string.settings_persona)) {
                ProfileIcon(state.settings.profileUri, state.settings.appName)
                OutlinedButton(onClick = { onAction(AgentAction.SetProfileImage) }) {
                    Text(stringResource(R.string.settings_profile_picker))
                }
                EditField(edited.appName, R.string.settings_agent_name, 1) { edited = edited.copy(appName = it.take(50)) }
                EditField(edited.ownerName, R.string.settings_owner_name, 1) { edited = edited.copy(ownerName = it.take(100)) }
                EditField(edited.personality, R.string.settings_personality, 4) { edited = edited.copy(personality = it.take(3000)) }
                EditField(edited.behavior, R.string.settings_behavior, 4) { edited = edited.copy(behavior = it.take(3000)) }
                EditField(edited.interests, R.string.settings_interests, 3) { edited = edited.copy(interests = it.take(2000)) }
            }
        }
        item {
            CardSection(stringResource(R.string.settings_proactive)) {
                ToggleRow(stringResource(R.string.settings_enable_proactive), state.proactive) {
                    onAction(AgentAction.ToggleProactive(it))
                }
                Text(stringResource(R.string.settings_proactive_note), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.settings_quiet_hours), style = MaterialTheme.typography.labelLarge)
                Options(
                    R.string.quiet_start, edited.quietStart, (0..23).toList(),
                    { stringResource(R.string.hour, it) },
                ) { edited = edited.copy(quietStart = it) }
                Options(
                    R.string.quiet_end, edited.quietEnd, (0..23).toList(),
                    { stringResource(R.string.hour, it) },
                ) { edited = edited.copy(quietEnd = it) }
                Options(R.string.settings_autonomy, edited.autonomy, listOf("low", "balanced", "high"), {
                    stringResource(when (it) {
                        "low" -> R.string.autonomy_low
                        "high" -> R.string.autonomy_high
                        else -> R.string.autonomy_balanced
                    })
                }) { edited = edited.copy(autonomy = it) }
                Options(R.string.settings_daily_limit, edited.dailyLimit, (1..12).toList(), {
                    stringResource(R.string.daily_count, it)
                }) { edited = edited.copy(dailyLimit = it) }
                ToggleRow(stringResource(R.string.settings_charging_only), edited.chargingOnly) { edited = edited.copy(chargingOnly = it) }
                ToggleRow(stringResource(R.string.settings_allow_low_battery), edited.allowLowBattery) {
                    edited = edited.copy(allowLowBattery = it)
                }
            }
        }
        item {
            CardSection(stringResource(R.string.settings_performance)) {
                Options(R.string.settings_backend, edited.preference, listOf("CPU", "GPU"), { it }) {
                    edited = edited.copy(preference = it)
                }
                Options(R.string.settings_context, edited.contextTokens, listOf(512, 768, 1024, 1536, 2048, 3072, 4096), {
                    stringResource(R.string.tokens, it)
                }) { edited = edited.copy(contextTokens = it) }
                Text(stringResource(R.string.settings_gpu_note), style = MaterialTheme.typography.bodySmall)
            }
        }
        item {
            CardSection(stringResource(R.string.settings_permissions)) {
                ToggleRow(stringResource(R.string.settings_network), state.networkAllowed) { onAction(AgentAction.ToggleNetwork(it)) }
                ToggleRow(stringResource(R.string.settings_calendar_tool), edited.toolCalendar) { edited = edited.copy(toolCalendar = it) }
                OutlinedButton(onClick = { onAction(AgentAction.RequestCalendar) }) { Text(stringResource(R.string.settings_calendar_request)) }
                ToggleRow(stringResource(R.string.settings_notification_tool), edited.toolNotificationRead) {
                    edited = edited.copy(toolNotificationRead = it)
                }
                OutlinedButton(onClick = { onAction(AgentAction.NotificationAccess) }) {
                    Text(stringResource(if (state.notificationAccess) R.string.settings_notification_access_on else R.string.settings_notification_access_off))
                }
                Text(stringResource(R.string.settings_notification_note), style = MaterialTheme.typography.bodySmall)
                if (state.notificationsAllowed) Text(stringResource(R.string.settings_send_notification_on))
                else OutlinedButton(onClick = { onAction(AgentAction.RequestNotifications) }) {
                    Text(stringResource(R.string.settings_send_notification_off))
                }
            }
        }
        item {
            Button(
                onClick = { onAction(AgentAction.SaveSettings(edited.copy(appName = edited.appName.trim()))) },
                enabled = edited.appName.isNotBlank() && edited != state.settings,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.settings_save)) }
        }
        item {
            CardSection(stringResource(R.string.settings_data)) {
                Text(stringResource(R.string.settings_data_info), style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { backup = true }, enabled = !state.busy) { Text(stringResource(R.string.backup)) }
                OutlinedButton(onClick = { restore = true }, enabled = !state.busy) { Text(stringResource(R.string.restore)) }
                TextButton(onClick = { deleteAll = true }, enabled = !state.busy) {
                    Text(stringResource(R.string.clear_data), color = MaterialTheme.colorScheme.error)
                }
            }
        }
        item { OutlinedButton(onClick = { showLicenses = true }) { Text(stringResource(R.string.open_source_licenses)) } }
        item { Text(stringResource(R.string.build_version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.labelMedium) }
    }
    if (showLicenses) LicensePanel { showLicenses = false }
    if (deleteAll) Confirm(R.string.clear_data, R.string.clear_data_body, { deleteAll = false }) {
        onAction(AgentAction.ClearAll); deleteAll = false
    }
    if (restore) Confirm(R.string.restore, R.string.restore_body, { restore = false }, R.string.restore) {
        onAction(AgentAction.Restore); restore = false
    }
    if (backup) Confirm(R.string.backup, R.string.backup_body, { backup = false }, R.string.backup) {
        onAction(AgentAction.Backup); backup = false
    }
}

@Composable
private fun EditField(value: String, label: Int, maxLines: Int, set: (String) -> Unit) {
    OutlinedTextField(value, set, label = { Text(stringResource(label)) }, maxLines = maxLines,
        singleLine = maxLines == 1, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun ToggleRow(title: String, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f).padding(end = 10.dp), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = enabled, onCheckedChange = onChange, modifier = Modifier.semantics { contentDescription = title })
    }
}

@Composable
private fun <T> Options(label: Int, value: T, values: List<T>, describe: @Composable (T) -> String, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }) {
            Text(stringResource(label) + ": " + describe(value))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 310.dp)) {
            values.forEach { option ->
                DropdownMenuItem(text = { Text(describe(option)) }, onClick = {
                    onSelect(option)
                    open = false
                })
            }
        }
    }
}

@Composable
private fun Confirm(title: Int, detail: Int, dismiss: () -> Unit, confirm: Int = R.string.delete, onConfirm: () -> Unit) {
    AlertDialog(onDismissRequest = dismiss, title = { Text(stringResource(title)) },
        text = { Text(stringResource(detail)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(confirm)) } },
        dismissButton = { TextButton(onClick = dismiss) { Text(stringResource(R.string.cancel)) } })
}
