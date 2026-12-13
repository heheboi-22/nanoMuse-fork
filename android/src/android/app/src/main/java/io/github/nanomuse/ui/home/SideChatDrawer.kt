package io.github.nanomuse.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openminis.app.R
import com.openminis.app.data.db.ChatSessionEntity
import com.openminis.app.data.repository.ChatRepository
import com.openminis.app.ui.theme.ChatColors
import io.github.nanomuse.cloud.NanoMuseCloud
import io.github.nanomuse.hub.DeviceConversations
import io.github.nanomuse.ui.cloud.deviceConversationColor
import io.github.nanomuse.ui.cloud.deviceConversationLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.DateFormat
import java.util.Date

/**
 * Muse's chats drawer: the agent's name, the "main chat" row, then side chats by topic, with
 * search, settings and "new" along the bottom. The archive glyph beside the section title opens
 * the full OpenMinis session list (folders, groups, search, bulk actions) — nothing upstream is
 * lost, it just moved one tap away.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SideChatDrawer(
    agentName: String,
    chatRepository: ChatRepository,
    mainSessionId: String?,
    currentSessionId: String?,
    currentDeviceChatId: String? = null,
    onOpenMain: () -> Unit,
    onOpenSession: (String) -> Unit,
    onOpenDeviceChat: (String) -> Unit = {},
    onNewChat: () -> Unit,
    onAllChats: () -> Unit = {},
    onSettings: () -> Unit,
    onSetMain: (String) -> Unit,
    onDeleteSession: ((String) -> Unit)? = null,
    onSystemFiles: (() -> Unit)? = null,
    onDevices: (() -> Unit)? = null,
    onCoding: (() -> Unit)? = null,
    directServerEnabled: Boolean = false,
    hermesThreads: List<io.github.nanomuse.server.HermesThreadMeta> = emptyList(),
    activeHermesThread: String = io.github.nanomuse.server.HermesStatus.MAIN_THREAD,
    onOpenHermesThread: (String) -> Unit = {},
    onDeleteHermesThread: (String) -> Unit = {},
    onPinHermesThread: (String) -> Unit = {},
    onUnpinHermesMain: () -> Unit = {},
    showDevices: Boolean = true,
) {
    val scope = rememberCoroutineScope()
    var renameTarget by remember { mutableStateOf<ChatSessionEntity?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<ChatSessionEntity?>(null) }
    val sessions by chatRepository.observeSessions().collectAsState(initial = emptyList())
    // nanoMuse: the account's other devices, for the row under the main chat
    val hubConnected by io.github.nanomuse.hub.Hub.connected.collectAsState()
    val hubDevices by io.github.nanomuse.hub.Hub.devices.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    var query by remember { mutableStateOf("") }
    val accountId = NanoMuseCloud.account(context)?.accountId?.takeIf { it.isNotBlank() }
    var deviceChats by remember(accountId) { mutableStateOf(emptyList<JSONObject>()) }
    LaunchedEffect(accountId, currentDeviceChatId) {
        deviceChats = if (accountId == null) emptyList() else runCatching {
            withContext(Dispatchers.IO) { DeviceConversations.open(context, accountId).list() }
        }.getOrDefault(emptyList())
    }
    val visibleDeviceChats = remember(deviceChats, hubDevices, query) {
        deviceChats.filter { row ->
            val target = hubDevices.find { it.id == row.optString("device") }
            query.isBlank() || (target?.name ?: row.optString("name")).contains(query, ignoreCase = true)
        }
    }
    val othersOnline = remember(hubDevices) { hubDevices.count { it.online && it.kind != "web" && it.id != io.github.nanomuse.hub.Hub.deviceId(context) } }
    // nanoMuse: computers whose runtime can show and steer coding agents (Cursor, Codex, Claude Code)
    val codingComputers = remember(hubDevices) {
        hubDevices.count { it.online && it.actions.contains("coding.sessions") && it.id != io.github.nanomuse.hub.Hub.deviceId(context) }
    }
    // nanoMuse: a chat from another device of the account is the same chat here (contract C8) — no
    // badge per chat; the turns written elsewhere carry "From Pixel 8" in the bubble instead
    val sideChats = remember(sessions, mainSessionId, query) {
        sessions
            .filter { it.id != mainSessionId }
            .filter { query.isBlank() || (it.title ?: "").contains(query, ignoreCase = true) }
            .sortedWith(compareByDescending<ChatSessionEntity> { it.pinnedAt ?: 0L }.thenByDescending { it.updatedAt })
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChatColors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // nanoMuse: Muse's drawer voice: the agent name big and plain, rows in
        // quiet pills, everything monochrome.
        val nmDark = ChatColors.isDark
        val nmRowSelected = if (nmDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.06f)
        val nmInk = ChatColors.primaryText
        val nmMuted = ChatColors.secondaryText
        Text(
            text = agentName,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = nmInk,
            modifier = Modifier.padding(start = 20.dp, top = 22.dp, end = 20.dp, bottom = 18.dp),
        )

        // Main chat row — selected when it is what the chat tab shows.
        val mainSelected = if (directServerEnabled) {
            activeHermesThread == io.github.nanomuse.server.HermesStatus.MAIN_THREAD
        } else {
            currentSessionId == null || currentSessionId == mainSessionId
        }
        val hermesMainMeta = hermesThreads.firstOrNull { it.isMain }
        val mainPinned = directServerEnabled && hermesMainMeta?.pinned == true
        var mainMenu by remember { mutableStateOf(false) }
        Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (mainSelected) nmRowSelected else Color.Transparent)
                .combinedClickable(
                    onClick = onOpenMain,
                    onLongClick = { if (mainPinned) mainMenu = true },
                )
                .padding(horizontal = 14.dp, vertical = 13.dp),
        ) {
            Icon(Icons.Outlined.Home, contentDescription = null, modifier = Modifier.size(22.dp), tint = nmInk)
            Spacer(Modifier.size(14.dp))
            Text(
                text = if (mainPinned && !hermesMainMeta?.title.isNullOrBlank()) {
                    hermesMainMeta.title
                } else {
                    stringResource(R.string.nm_drawer_main_chat)
                },
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = nmInk,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (mainPinned) {
                    Icon(
                        Icons.Outlined.PushPin,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = nmMuted,
                    )
                }
                io.github.nanomuse.ui.chat.ChatRunningIndicator(mainSessionId, nmMuted)
                io.github.nanomuse.ui.chat.UnreadReplyDot(mainSessionId)
            }
        }
        DropdownMenu(expanded = mainMenu, onDismissRequest = { mainMenu = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.nm_drawer_unpin_main)) },
                onClick = { mainMenu = false; onUnpinHermesMain() },
            )
        }
        }

        // nanoMuse: Devices — the account's other Muses, one tap away like a chat (docs/every-device.md)
        if (onDevices != null && showDevices) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onDevices)
                    .padding(horizontal = 14.dp, vertical = 13.dp),
            ) {
                Icon(Icons.Outlined.Devices, contentDescription = null, modifier = Modifier.size(22.dp), tint = nmInk)
                Spacer(Modifier.size(14.dp))
                Text(
                    text = stringResource(R.string.nm_devices_title),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = nmInk,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = when {
                        !hubConnected -> stringResource(R.string.nm_devices_off)
                        othersOnline == 0 -> stringResource(R.string.nm_hub_service_alone_short)
                        else -> pluralStringResource(R.plurals.nm_hub_service_devices, othersOnline, othersOnline)
                    },
                    fontSize = 13.sp,
                    color = nmMuted,
                )
            }
        }

        // nanoMuse: Coding — the coding agents on the account's computers, shown once one is online
        if (onCoding != null && codingComputers > 0) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onCoding)
                    .padding(horizontal = 14.dp, vertical = 13.dp),
            ) {
                Icon(Icons.Outlined.Terminal, contentDescription = null, modifier = Modifier.size(22.dp), tint = nmInk)
                Spacer(Modifier.size(14.dp))
                Text(
                    text = stringResource(R.string.nm_coding_title),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = nmInk,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = codingComputers.toString(),
                    fontSize = 13.sp,
                    color = nmMuted,
                )
            }
        }

        if (visibleDeviceChats.isNotEmpty()) {
            Text(
                text = stringResource(R.string.nm_device_chats).uppercase(),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
                color = nmMuted,
                modifier = Modifier.padding(start = 26.dp, end = 12.dp, top = 14.dp, bottom = 4.dp),
            )
            Column(Modifier.heightIn(max = 200.dp).fillMaxWidth().verticalScroll(rememberScrollState())) {
                visibleDeviceChats.forEach { row ->
                    val id = row.getString("id")
                    val deviceId = row.getString("device")
                    val target = hubDevices.find { it.id == deviceId }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 1.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (id == currentDeviceChatId) nmRowSelected else Color.Transparent)
                            .clickable { onOpenDeviceChat(id) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            imageVector = if ((target?.kind ?: row.optString("kind")) == "phone") {
                                Icons.Outlined.Smartphone
                            } else {
                                Icons.Outlined.Computer
                            },
                            contentDescription = null,
                            tint = deviceConversationColor(deviceId),
                            modifier = Modifier.padding(end = 10.dp).size(18.dp),
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "${target?.name ?: row.getString("name")} · ${deviceId.takeLast(6)}",
                                fontSize = 14.sp,
                                color = deviceConversationColor(deviceId),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(if (target?.online == true) R.string.nm_devices_online else R.string.nm_devices_offline),
                                fontSize = 12.sp,
                                color = nmMuted,
                            )
                        }
                    }
                }
            }
        }

        if (!directServerEnabled) Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 26.dp, end = 12.dp, top = 14.dp, bottom = 4.dp),
        ) {
            Text(
                text = stringResource(R.string.nm_drawer_side_chats).uppercase(),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
                color = nmMuted,
                modifier = Modifier.weight(1f),
            )
        }

        if (directServerEnabled) {
            val filteredThreads = remember(hermesThreads, query) {
                hermesThreads
                    .filter { !it.isMain }
                    .filter { query.isBlank() || it.title.contains(query, ignoreCase = true) || it.id.contains(query, ignoreCase = true) }
            }
            // nanoMuse: group Hermes threads by channel like the web sidebar
            // (web/src/components/sidebar-groups.ts): Side Chats, Telegram,
            // Cron, then the rest alphabetically.
            val threadGroups = remember(filteredThreads) { groupHermesThreads(filteredThreads) }
            val collapsedGroups = remember { mutableStateMapOf<String, Boolean>() }
            val expandedGroups = remember { mutableStateMapOf<String, Boolean>() }
            val searching = query.isNotBlank()
            if (filteredThreads.isEmpty()) {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        Icons.Outlined.Forum,
                        contentDescription = null,
                        tint = nmMuted,
                        modifier = Modifier.size(30.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.nm_drawer_empty_title),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = nmInk,
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 4.dp)) {
                    threadGroups.forEach { group ->
                        val collapsed = !searching && collapsedGroups[group.key] == true
                        val expanded = searching || expandedGroups[group.key] == true
                        val visible = when {
                            collapsed -> emptyList()
                            expanded -> group.items
                            else -> group.items.take(HERMES_GROUP_VISIBLE)
                        }
                        item(key = "group:${group.key}") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { collapsedGroups[group.key] = !collapsed }
                                    .padding(start = 26.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
                            ) {
                                Text(
                                    text = group.label.uppercase(),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.sp,
                                    color = nmMuted,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = group.items.size.toString(),
                                    fontSize = 12.sp,
                                    color = nmMuted,
                                )
                                Spacer(Modifier.size(4.dp))
                                Icon(
                                    imageVector = if (collapsed) Icons.Outlined.ExpandMore else Icons.Outlined.ExpandLess,
                                    contentDescription = null,
                                    tint = nmMuted,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        items(visible, key = { it.id }) { thread ->
                            var menu by remember { mutableStateOf(false) }
                            Box {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .padding(horizontal = 12.dp, vertical = 1.dp)
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (thread.id == activeHermesThread) nmRowSelected else Color.Transparent)
                                        .combinedClickable(
                                            onClick = { onOpenHermesThread(thread.id) },
                                            onLongClick = { menu = true },
                                        )
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                ) {
                                    Text(
                                        text = cleanHermesThreadTitle(thread, group.key),
                                        fontSize = 15.sp,
                                        color = nmInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.nm_drawer_pin_main)) },
                                        leadingIcon = {
                                            Icon(Icons.Outlined.PushPin, contentDescription = null)
                                        },
                                        onClick = { menu = false; onPinHermesThread(thread.id) },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.nm_server_delete_thread)) },
                                        onClick = { menu = false; onDeleteHermesThread(thread.id) },
                                    )
                                }
                            }
                        }
                        if (!collapsed && !searching && group.items.size > HERMES_GROUP_VISIBLE) {
                            item(key = "more:${group.key}") {
                                Text(
                                    text = if (expanded) {
                                        stringResource(R.string.nm_risk_preview_show_less)
                                    } else {
                                        stringResource(
                                            R.string.nm_models_show_more,
                                            group.items.size - HERMES_GROUP_VISIBLE,
                                        )
                                    },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = nmMuted,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { expandedGroups[group.key] = !expanded }
                                        .padding(start = 26.dp, end = 16.dp, top = 6.dp, bottom = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
        } else if (sideChats.isEmpty() && visibleDeviceChats.isEmpty()) {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    Icons.Outlined.Forum,
                    contentDescription = null,
                    tint = nmMuted,
                    modifier = Modifier.size(30.dp),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.nm_drawer_empty_title),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = nmInk,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.nm_drawer_empty_body),
                    fontSize = 13.sp,
                    color = nmMuted,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 4.dp)) {
                items(sideChats, key = { it.id }) { session ->
                    SideChatRow(
                        session = session,
                        selected = session.id == currentSessionId,
                        selectedFill = nmRowSelected,
                        ink = nmInk,
                        muted = nmMuted,
                        onClick = { onOpenSession(session.id) },
                        onSetMain = { onSetMain(session.id) },
                        onRename = {
                            renameTarget = session
                            renameText = session.title.orEmpty()
                        },
                        onDelete = { deleteTarget = session },
                    )
                }
            }
        }

        // Bottom strip: settings · search · new, Muse's circular buttons round a search pill.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, bottom = 10.dp, top = 6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(nmRowSelected)
                    .clickable(onClick = onSettings),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.nm_drawer_settings), tint = nmInk, modifier = Modifier.size(22.dp))
            }
            if (onSystemFiles != null) {
                Spacer(Modifier.size(8.dp))
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(nmRowSelected)
                        .clickable(onClick = onSystemFiles),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Outlined.Description, contentDescription = stringResource(R.string.nm_sysfiles_title), tint = nmInk, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.size(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(nmRowSelected)
                    .padding(horizontal = 14.dp),
            ) {
                Icon(Icons.Outlined.Search, contentDescription = null, tint = nmMuted, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            stringResource(R.string.nm_drawer_search),
                            color = nmMuted,
                            fontSize = 15.sp,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = LocalTextStyle.current.copy(color = nmInk, fontSize = 15.sp),
                        cursorBrush = SolidColor(nmInk),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Spacer(Modifier.size(8.dp))
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(nmRowSelected)
                    .clickable(onClick = onNewChat),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.nm_drawer_new_chat), tint = nmInk, modifier = Modifier.size(22.dp))
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(stringResource(R.string.nm_chat_menu_rename)) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = renameText.trim()
                        renameTarget = null
                        if (trimmed.isNotEmpty()) {
                            scope.launch(Dispatchers.IO) {
                                chatRepository.updateSessionTitle(target.id, trimmed)
                            }
                        }
                    },
                ) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.delete)) },
            text = {
                Text(target.title?.takeIf { it.isNotBlank() } ?: stringResource(R.string.nm_drawer_untitled))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = target.id
                        deleteTarget = null
                        if (onDeleteSession != null) {
                            onDeleteSession(id)
                        } else {
                            scope.launch(Dispatchers.IO) {
                                chatRepository.deleteSession(id)
                            }
                        }
                    },
                ) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SideChatRow(
    session: ChatSessionEntity,
    selected: Boolean,
    selectedFill: androidx.compose.ui.graphics.Color,
    ink: androidx.compose.ui.graphics.Color,
    muted: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    onSetMain: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 1.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (selected) selectedFill else Color.Transparent)
                .combinedClickable(onClick = onClick, onLongClick = { menu = true })
                .padding(horizontal = 14.dp, vertical = 11.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {

                Text(
                    text = session.title?.takeIf { it.isNotBlank() } ?: stringResource(R.string.nm_drawer_untitled),
                    fontSize = 15.sp,
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                io.github.nanomuse.ui.chat.ChatRunningIndicator(session.id, muted)
                io.github.nanomuse.ui.chat.UnreadReplyDot(session.id)
            }
            Spacer(Modifier.size(10.dp))
            Text(
                text = relativeDay(androidx.compose.ui.platform.LocalContext.current, session.updatedAt),
                fontSize = 12.sp,
                color = muted,
            )
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.nm_drawer_set_main)) },
                onClick = { menu = false; onSetMain() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.nm_chat_menu_rename)) },
                leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) },
                onClick = { menu = false; onRename() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp)) },
                onClick = { menu = false; onDelete() },
            )
        }
    }
}

internal fun relativeDay(context: android.content.Context, ms: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - ms
    return when {
        diff < 60_000L -> context.getString(R.string.nm_time_just_now)
        android.text.format.DateUtils.isToday(ms) -> DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(ms))
        diff < 7L * 24 * 3600_000L -> java.text.SimpleDateFormat("EEE", java.util.Locale.getDefault()).format(Date(ms))
        else -> DateFormat.getDateInstance(DateFormat.SHORT).format(Date(ms))
    }
}

// ---------------------------------------------------------------------------
// Hermes thread grouping, ported from web/src/components/sidebar-groups.ts so
// the drawer and the web sidebar agree on channels, order and clean titles.

private const val HERMES_GROUP_VISIBLE = 5

private data class HermesThreadGroup(
    val key: String,
    val label: String,
    val items: List<io.github.nanomuse.server.HermesThreadMeta>,
)

private val HERMES_CHANNEL_ALIASES = mapOf(
    "side" to "side_chats", "side_chat" to "side_chats", "side_chats" to "side_chats",
    "web" to "side_chats", "tui" to "side_chats", "hermes" to "side_chats",
    "app" to "side_chats", "nanomuse" to "side_chats", "direct" to "side_chats",
    "chat" to "side_chats", "local" to "side_chats",
    "telegram" to "telegram", "tg" to "telegram",
    "cron" to "cron", "cronjob" to "cron", "cron_job" to "cron",
    "schedule" to "cron", "scheduled" to "cron",
    "discord" to "discord",
    "whatsapp" to "whatsapp", "wa" to "whatsapp",
    "cli" to "cli", "terminal" to "cli", "shell" to "cli",
    "slack" to "slack", "signal" to "signal",
    "email" to "email", "mail" to "email", "matrix" to "matrix",
)

private val HERMES_CHANNEL_LABELS = mapOf(
    "side_chats" to "Side Chats",
    "telegram" to "Telegram",
    "cron" to "Cron",
    "discord" to "Discord",
    "whatsapp" to "WhatsApp",
    "cli" to "CLI",
    "slack" to "Slack",
    "signal" to "Signal",
    "email" to "Email",
    "matrix" to "Matrix",
)

private val HERMES_GENERIC_SOURCES = setOf(
    "", "hermes", "unknown", "default", "web", "tui", "app", "nanomuse",
    "direct", "chat", "local",
)

private fun normalizeChannelToken(raw: String): String =
    raw.trim().lowercase()
        .replace(Regex("[^a-z0-9_-]+"), "_")
        .trim('_')

private fun resolveHermesChannel(
    thread: io.github.nanomuse.server.HermesThreadMeta,
): String {
    val rawChan = normalizeChannelToken(thread.channel)
    if (rawChan.isNotEmpty() && rawChan !in HERMES_GENERIC_SOURCES) {
        return HERMES_CHANNEL_ALIASES[rawChan] ?: rawChan
    }
    val rawSrc = normalizeChannelToken(thread.source)
    if (rawSrc.isNotEmpty() && rawSrc !in HERMES_GENERIC_SOURCES) {
        return HERMES_CHANNEL_ALIASES[rawSrc] ?: rawSrc
    }
    val title = thread.title.trim()
    Regex("^\\s*\\[([a-zA-Z0-9_-]+)]").find(title)?.let { match ->
        val tok = normalizeChannelToken(match.groupValues[1])
        if (tok.isNotEmpty()) return HERMES_CHANNEL_ALIASES[tok] ?: tok
    }
    Regex("^\\s*([a-zA-Z0-9_-]+)\\s*[:·]").find(title)?.let { match ->
        val mapped = HERMES_CHANNEL_ALIASES[normalizeChannelToken(match.groupValues[1])]
        if (mapped != null && mapped != "side_chats") return mapped
    }
    val lowerTitle = title.lowercase()
    val lowerId = thread.id.trim().lowercase()
    val prefixes = listOf(
        "cron" to "cron", "telegram" to "telegram", "tg_" to "telegram",
        "tg:" to "telegram", "discord" to "discord", "whatsapp" to "whatsapp",
        "wa_" to "whatsapp", "wa:" to "whatsapp", "cli_" to "cli",
        "cli:" to "cli", "slack" to "slack", "signal" to "signal",
        "matrix" to "matrix",
    )
    for ((prefix, chan) in prefixes) {
        if (lowerId.startsWith(prefix) || lowerId.startsWith("h_$prefix")) return chan
        if (lowerTitle.startsWith(prefix) &&
            (lowerTitle.length == prefix.length ||
                lowerTitle[prefix.length] in " \t:-_/·")
        ) {
            return chan
        }
    }
    if (rawChan.isNotEmpty()) return HERMES_CHANNEL_ALIASES[rawChan] ?: rawChan
    if (rawSrc.isNotEmpty()) return HERMES_CHANNEL_ALIASES[rawSrc] ?: rawSrc
    return "side_chats"
}

private fun hermesChannelLabel(channel: String): String =
    HERMES_CHANNEL_LABELS[channel]
        ?: channel.replace(Regex("[_-]+"), " ")
            .split(" ")
            .joinToString(" ") { word ->
                word.replaceFirstChar { it.uppercase() }
            }

private fun cleanHermesThreadTitle(
    thread: io.github.nanomuse.server.HermesThreadMeta,
    channel: String,
): String {
    val raw = thread.title.trim()
    if (raw.isEmpty()) return thread.id
    // Drop the "[telegram]" style prefix the group header already says.
    val stripped = raw.replace(Regex("^(?:\\s*\\[[a-zA-Z0-9_-]+]\\s*)+"), "").trim()
    return stripped.ifEmpty { raw }
}

private fun groupHermesThreads(
    threads: List<io.github.nanomuse.server.HermesThreadMeta>,
): List<HermesThreadGroup> {
    val priority = mapOf("side_chats" to 0, "telegram" to 1, "cron" to 2)
    return threads
        .filterNot { it.isMain }
        .groupBy { resolveHermesChannel(it) }
        .map { (key, items) ->
            HermesThreadGroup(
                key = key,
                label = hermesChannelLabel(key),
                items = items.sortedByDescending { it.updatedAt },
            )
        }
        .filter { it.items.isNotEmpty() }
        .sortedWith(
            compareBy<HermesThreadGroup> { priority[it.key] ?: 3 }
                .thenBy { it.label.lowercase() },
        )
}
