package io.github.nanomuse.ui.server

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.openminis.app.R
import com.openminis.app.ui.chat.StreamingMarkdownText
import com.openminis.app.ui.theme.ChatColors
import io.github.nanomuse.server.HermesAttachment
import io.github.nanomuse.server.HermesPendingUpload
import io.github.nanomuse.server.HermesQueuedMessage
import io.github.nanomuse.server.HermesServerStore
import io.github.nanomuse.server.HermesStatus
import io.github.nanomuse.server.HermesStream
import io.github.nanomuse.server.HermesTimelineEvent
import io.github.nanomuse.ui.avatar.AgentMood
import io.github.nanomuse.ui.home.MuseHeader
import io.github.nanomuse.ui.home.MuseRoundButton
import io.github.nanomuse.ui.home.MuseTones
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.time.Instant
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun HermesChatScreen(
    bottomBarHeight: Dp,
    onOpenDrawer: () -> Unit,
    onOpenServerSettings: () -> Unit,
    onOpenAgentProfile: () -> Unit = {},
) {
    val context = LocalContext.current
    val state by HermesServerStore.state.collectAsState()
    var input by rememberSaveable { mutableStateOf("") }
    var menuOpen by remember { mutableStateOf(false) }
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val scope = rememberCoroutineScope()

    // Attachments picked on the phone, uploaded when the message is sent.
    val pendingAttachments = remember { mutableStateListOf<PendingAttachmentUi>() }
    var attachMenuOpen by remember { mutableStateOf(false) }
    fun addPickedUris(uris: List<Uri>) {
        for (uri in uris) {
            if (pendingAttachments.size >= 10) break
            if (pendingAttachments.any { it.uri == uri }) continue
            pendingAttachments.add(describePickedUri(context, uri))
        }
    }
    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(10),
    ) { uris -> addPickedUris(uris) }
    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris -> addPickedUris(uris) }

    // Dictation fills the composer; hidden when the phone has no recognizer.
    val speechAvailable = remember {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .resolveActivity(context.packageManager) != null
    }
    val speechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val spoken = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
            ?.trim()
        if (!spoken.isNullOrEmpty()) {
            input = if (input.isBlank()) spoken else input.trimEnd() + " " + spoken
        }
    }
    fun startDictation() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        runCatching { speechLauncher.launch(intent) }
    }

    // Voice note: record to cache, upload as an audio attachment on send.
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordingFile by remember { mutableStateOf<File?>(null) }
    var recordingStartedAt by remember { mutableLongStateOf(0L) }
    var recordingElapsedMs by remember { mutableLongStateOf(0L) }
    val isRecording = recorder != null
    LaunchedEffect(isRecording) {
        while (isRecording) {
            recordingElapsedMs = System.currentTimeMillis() - recordingStartedAt
            delay(250)
        }
    }
    fun stopRecording(send: Boolean) {
        val active = recorder ?: return
        val file = recordingFile
        recorder = null
        recordingFile = null
        runCatching { active.stop() }
        runCatching { active.release() }
        if (send && file != null && file.length() > 0) {
            val threadId = HermesServerStore.state.value.activeThread
            val lang = Locale.getDefault().toLanguageTag()
            scope.launch {
                val bytes = withContext(Dispatchers.IO) { file.readBytes() }
                HermesServerStore.sendMessage(
                    threadId = threadId,
                    text = "",
                    language = lang,
                    pendingFiles = listOf(
                        HermesPendingUpload(file.name, "audio/mp4", bytes),
                    ),
                )
                withContext(Dispatchers.IO) { file.delete() }
            }
        } else {
            file?.delete()
        }
    }
    fun startRecording() {
        val file = File(
            context.cacheDir,
            "voice-note-" + System.currentTimeMillis() + ".m4a",
        )
        val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION") MediaRecorder()
        }
        runCatching {
            rec.setAudioSource(MediaRecorder.AudioSource.MIC)
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            rec.setAudioEncodingBitRate(64_000)
            rec.setAudioSamplingRate(44_100)
            rec.setOutputFile(file.absolutePath)
            rec.prepare()
            rec.start()
        }.onSuccess {
            recorder = rec
            recordingFile = file
            recordingStartedAt = System.currentTimeMillis()
            recordingElapsedMs = 0
        }.onFailure {
            runCatching { rec.release() }
            file.delete()
            Toast.makeText(context, it.message ?: "Recording failed", Toast.LENGTH_SHORT).show()
        }
    }
    val recordPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> if (granted) startRecording() }
    fun requestRecording() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) startRecording() else recordPermission.launch(Manifest.permission.RECORD_AUDIO)
    }

    fun sendCurrent() {
        val text = input.trim()
        if (text.isEmpty() && pendingAttachments.isEmpty()) return
        val threadId = HermesServerStore.state.value.activeThread
        val picked = pendingAttachments.toList()
        input = ""
        pendingAttachments.clear()
        val lang = Locale.getDefault().toLanguageTag()
        scope.launch {
            val uploads = withContext(Dispatchers.IO) {
                picked.mapNotNull { item ->
                    runCatching {
                        val bytes = context.contentResolver.openInputStream(item.uri)
                            ?.use { it.readBytes() }
                            ?: return@runCatching null
                        HermesPendingUpload(item.name, item.mime, bytes)
                    }.getOrNull()
                }
            }
            HermesServerStore.sendMessage(
                threadId = threadId,
                text = text,
                language = lang,
                pendingFiles = uploads,
            )
        }
    }

    LaunchedEffect(Unit) {
        HermesServerStore.ensureConnected(context)
    }

    val events = state.activeEvents
    // Tool call cards are kept out of the main chat timeline and shown in AgentProfileScreen Tab 1.
    val visibleEvents = remember(events) {
        events.filterNot { it is HermesTimelineEvent.Tool }
    }
    val stream = state.activeStream

    val nearBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: return@derivedStateOf true
            lastVisible >= info.totalItemsCount - 2
        }
    }
    val queued = state.activeQueued
    // Stick-to-bottom: only follow new content while the reader is parked at
    // the bottom. The moment they drag/fling away we detach, and no
    // programmatic scroll may fight the fling (that was the "nyangkut"
    // stall: per-token scrollToItem cancelled the fling mid-flight).
    var stickToBottom by remember { mutableStateOf(true) }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress to nearBottom }
            .collect { (scrolling, near) -> if (scrolling) stickToBottom = near }
    }
    // Reset the anchor when switching threads: land at the newest message.
    var landedThread by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(state.activeThread, visibleEvents.size) {
        if (landedThread != state.activeThread && visibleEvents.isNotEmpty()) {
            landedThread = state.activeThread
            stickToBottom = true
            val total = visibleEvents.size + queued.size +
                (if (stream != null) 1 else 0) + (if (state.activeHasMore) 1 else 0)
            if (total > 0) listState.scrollToItem(total - 1, Int.MAX_VALUE)
        }
    }
    var lastEventCount by remember { mutableStateOf(0) }
    LaunchedEffect(visibleEvents.size, queued.size) {
        val grew = visibleEvents.size > lastEventCount
        lastEventCount = visibleEvents.size
        if (!grew || landedThread != state.activeThread) return@LaunchedEffect
        val total = visibleEvents.size + queued.size + (if (stream != null) 1 else 0) +
            (if (state.activeHasMore) 1 else 0)
        if (total <= 0) return@LaunchedEffect
        val ownMessage = visibleEvents.lastOrNull() is HermesTimelineEvent.User
        if (ownMessage) {
            // The reader just sent this: always bring it into view.
            stickToBottom = true
            listState.animateScrollToItem(total - 1, Int.MAX_VALUE)
        } else if (stickToBottom && !listState.isScrollInProgress) {
            listState.animateScrollToItem(total - 1, Int.MAX_VALUE)
        }
    }
    LaunchedEffect(stream?.text?.length, stream?.reasoning?.length) {
        if (stream == null || !stickToBottom || listState.isScrollInProgress) {
            return@LaunchedEffect
        }
        val total = visibleEvents.size + queued.size +
            (if (state.activeHasMore) 1 else 0) + 1
        // Skip the scroll call entirely when the stream bubble's bottom is
        // already inside the viewport: a no-op scrollToItem still cancels
        // any running fling animation.
        val info = listState.layoutInfo
        val last = info.visibleItemsInfo.lastOrNull { it.index == total - 1 }
        val alreadyVisible = last != null &&
            last.offset + last.size <= info.viewportEndOffset + 8
        if (!alreadyVisible) {
            listState.scrollToItem(total - 1, Int.MAX_VALUE)
        }
    }

    val agentName = state.profile?.name?.ifBlank { null } ?: stringResource(R.string.app_name)
    val pendingCount = state.pendingApprovals.size
    val mood = when {
        state.authError || state.status.state == "error" -> AgentMood.ERROR
        state.status.isWaiting || pendingCount > 0 -> AgentMood.WAITING
        state.isActiveThreadWorking || state.status.isWorking -> AgentMood.WORKING
        else -> AgentMood.IDLE
    }
    val statusLine = when {
        state.authError -> stringResource(R.string.nm_server_auth_error)
        pendingCount > 0 -> stringResource(R.string.nm_server_approval_allow_once)
        state.isActiveThreadWorking || state.status.isWorking ->
            state.status.detail.ifBlank { stringResource(R.string.nm_server_thinking) }
        !state.connected -> stringResource(R.string.nm_devices_off)
        else -> null
    }
    val statusColor = when {
        state.authError -> MaterialTheme.colorScheme.error
        state.isActiveThreadWorking || state.status.isWorking || pendingCount > 0 -> MuseTones.action
        else -> ChatColors.secondaryText
    }
    val sideChatTitle = if (state.activeThread != HermesStatus.MAIN_THREAD) {
        state.activeThreadMeta?.title?.ifBlank { null } ?: state.activeThread
    } else {
        null
    }

    val density = LocalDensity.current
    var headerHeightPx by remember { mutableStateOf(0) }
    val headerHeightDp = with(density) { headerHeightPx.toDp() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChatColors.background)
            .imePadding()
            .padding(bottom = bottomBarHeight),
    ) {
        // Timeline fills up to the top edge; MuseHeader floats over it with a soft top scrim
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (visibleEvents.isEmpty() && stream == null && queued.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = headerHeightDp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (state.loadingThread == state.activeThread) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    } else {
                        Text(
                            text = stringResource(R.string.nm_server_empty_chat),
                            style = MaterialTheme.typography.bodyMedium,
                            color = ChatColors.secondaryText,
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = if (headerHeightDp > 0.dp) headerHeightDp + 4.dp else 132.dp,
                        bottom = 10.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (state.activeHasMore) {
                        item(key = "load_more", contentType = "load_more") {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                TextButton(onClick = {
                                    val firstTs = events.firstOrNull()?.ts
                                    HermesServerStore.loadThreadEvents(state.activeThread, before = firstTs)
                                }) {
                                    Text(stringResource(R.string.nm_server_load_older))
                                }
                            }
                        }
                    }
                    itemsIndexed(
                        visibleEvents,
                        key = { _, ev -> ev.id },
                        contentType = { _, ev -> ev::class.simpleName ?: "event" },
                    ) { idx, ev ->
                        val prev = visibleEvents.getOrNull(idx - 1)
                        // Smooth in/out for the just-sent bubble and the
                        // stream -> final swap instead of a hard cut.
                        Box(Modifier.animateItem()) {
                        Column {
                        val divider = formatDividerIfNeeded(prev?.ts, ev.ts)
                        if (divider != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = divider,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = ChatColors.secondaryText,
                                )
                            }
                        }
                        HermesEventItem(
                            event = ev,
                            onApprove = { id, scopeChoice ->
                                HermesServerStore.decideApproval(id, approved = true, scopeChoice = scopeChoice)
                            },
                            onDeny = { id ->
                                HermesServerStore.decideApproval(id, approved = false)
                            },
                            onAnswerQuestion = { id, option ->
                                HermesServerStore.decideApproval(
                                    id,
                                    approved = true,
                                    scopeChoice = "once",
                                    reason = option,
                                )
                            },
                            onEditUser = { text -> input = text },
                            onRetryUser = { user ->
                                HermesServerStore.sendMessage(
                                    threadId = state.activeThread,
                                    text = user.text,
                                    language = Locale.getDefault().toLanguageTag(),
                                    uploadedFiles = user.files,
                                )
                            },
                        )
                        }
                        }
                    }
                    if (stream != null && (stream.text.isNotBlank() || stream.reasoning.isNotBlank())) {
                        item(key = "stream:${stream.id}", contentType = "stream") {
                            HermesStreamingBubble(stream = stream)
                        }
                    } else if (state.isActiveThreadWorking && pendingCount == 0) {
                        item(key = "typing_indicator", contentType = "typing") {
                            HermesTypingIndicatorBubble()
                        }
                    }
                    items(queued, key = { it.id }, contentType = { "queued" }) { queuedMessage ->
                        HermesQueuedBubble(
                            queued = queuedMessage,
                            onCancel = {
                                HermesServerStore.cancelQueued(state.activeThread, queuedMessage.id)
                            },
                        )
                    }
                }
            }

            // Soft top scrim so messages dissolve smoothly behind the floating avatar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (headerHeightDp > 0.dp) headerHeightDp + 18.dp else 148.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            0f to ChatColors.background,
                            0.55f to ChatColors.background.copy(alpha = 0.72f),
                            1f to Color.Transparent,
                        ),
                    ),
            )

            // Floating Muse character avatar header — tapping avatar or name pill opens the 5-tab profile sheet
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .onSizeChanged { headerHeightPx = it.height },
            ) {
                MuseHeader(
                    mood = mood,
                    name = agentName,
                    statusLine = statusLine,
                    statusColor = statusColor,
                    onAvatarClick = onOpenAgentProfile,
                    onNameClick = onOpenAgentProfile,
                    leading = {
                        MuseRoundButton(
                            icon = Icons.Filled.Menu,
                            contentDescription = stringResource(R.string.nm_server_title),
                            onClick = onOpenDrawer,
                        )
                    },
                    trailing = {
                        Box {
                            MuseRoundButton(
                                icon = Icons.Filled.MoreHoriz,
                                contentDescription = stringResource(R.string.nm_more),
                                onClick = { menuOpen = true },
                            )
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.nm_server_clear_chat)) },
                                    onClick = {
                                        menuOpen = false
                                        HermesServerStore.clearThread(state.activeThread)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.nm_server_title)) },
                                    leadingIcon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                                    onClick = {
                                        menuOpen = false
                                        onOpenServerSettings()
                                    },
                                )
                            }
                        }
                    },
                )

                if (!sideChatTitle.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MuseTones.fill.copy(alpha = 0.92f),
                        ) {
                            Text(
                                text = sideChatTitle,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = ChatColors.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            )
                        }
                    }
                }

                if (state.authError) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.nm_server_auth_error),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onOpenServerSettings) {
                                Text(stringResource(R.string.nm_server_title))
                            }
                        }
                    }
                }

                state.error?.takeIf { it.isNotBlank() }?.let { err ->
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }

        // Composer — Muse pill bar with attachments, dictation and queueing
        Surface(
            color = MuseTones.surface,
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Column {
                if (pendingAttachments.isNotEmpty() && !isRecording) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(start = 12.dp, end = 12.dp, top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pendingAttachments.forEach { item ->
                            PendingAttachmentChip(
                                item = item,
                                onRemove = { pendingAttachments.remove(item) },
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (isRecording) {
                        Box(
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error),
                        )
                        Text(
                            text = stringResource(R.string.nm_server_recording) + "  " +
                                formatElapsed(recordingElapsedMs),
                            color = ChatColors.primaryText,
                            fontSize = 15.sp,
                            modifier = Modifier.weight(1f).padding(start = 6.dp),
                        )
                        ComposerIconButton(
                            icon = Icons.Filled.Close,
                            description = stringResource(android.R.string.cancel),
                            onClick = { stopRecording(send = false) },
                        )
                        Surface(
                            onClick = { stopRecording(send = true) },
                            shape = CircleShape,
                            color = ChatColors.userBubble,
                            modifier = Modifier.size(38.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Filled.ArrowUpward,
                                    contentDescription = stringResource(R.string.nm_server_send),
                                    tint = ChatColors.onUserBubble,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    } else {
                        Box {
                            ComposerIconButton(
                                icon = Icons.Filled.Add,
                                description = stringResource(R.string.nm_server_attach),
                                onClick = { attachMenuOpen = true },
                            )
                            DropdownMenu(
                                expanded = attachMenuOpen,
                                onDismissRequest = { attachMenuOpen = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.nm_server_attach_photo)) },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.PhotoLibrary, contentDescription = null)
                                    },
                                    onClick = {
                                        attachMenuOpen = false
                                        photoPicker.launch(
                                            PickVisualMediaRequest(
                                                ActivityResultContracts.PickVisualMedia.ImageAndVideo,
                                            ),
                                        )
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.nm_server_attach_file)) },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.AttachFile, contentDescription = null)
                                    },
                                    onClick = {
                                        attachMenuOpen = false
                                        filePicker.launch(arrayOf("*/*"))
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.nm_server_voice_note)) },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.Mic, contentDescription = null)
                                    },
                                    onClick = {
                                        attachMenuOpen = false
                                        requestRecording()
                                    },
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (input.isEmpty()) {
                                Text(
                                    text = sideChatTitle?.replace(Regex("^\\[[^\\]]+\\]\\s*"), "")?.takeIf { it.isNotBlank() }?.let {
                                        stringResource(R.string.nm_server_message_in, it)
                                    } ?: stringResource(
                                        R.string.nm_server_message_in,
                                        agentName,
                                    ),
                                    color = ChatColors.secondaryText,
                                    fontSize = 16.sp,
                                )
                            }
                            BasicTextField(
                                value = input,
                                onValueChange = { input = it },
                                textStyle = TextStyle(
                                    color = ChatColors.primaryText,
                                    fontSize = 16.sp,
                                    lineHeight = 22.sp,
                                ),
                                cursorBrush = SolidColor(MuseTones.action),
                                maxLines = 5,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        val hasContent = input.isNotBlank() || pendingAttachments.isNotEmpty()
                        if (state.isActiveThreadWorking) {
                            Surface(
                                onClick = { HermesServerStore.stopThread(state.activeThread) },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(38.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Filled.Stop,
                                        contentDescription = stringResource(R.string.nm_server_stop),
                                        tint = MaterialTheme.colorScheme.onError,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                        if (hasContent) {
                            Surface(
                                onClick = { sendCurrent() },
                                shape = CircleShape,
                                color = ChatColors.userBubble,
                                modifier = Modifier.size(38.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Filled.ArrowUpward,
                                        contentDescription = stringResource(
                                            if (state.isActiveThreadWorking) {
                                                R.string.nm_composer_enqueue
                                            } else {
                                                R.string.nm_server_send
                                            },
                                        ),
                                        tint = ChatColors.onUserBubble,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                        } else if (!state.isActiveThreadWorking && speechAvailable) {
                            ComposerIconButton(
                                icon = Icons.Outlined.Mic,
                                description = stringResource(R.string.nm_server_voice_input),
                                onClick = { startDictation() },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ComposerIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = ChatColors.primaryText,
            modifier = Modifier.size(22.dp),
        )
    }
}

private data class PendingAttachmentUi(
    val uri: Uri,
    val name: String,
    val mime: String,
    val size: Long,
) {
    val isImage: Boolean get() = mime.startsWith("image/")
}

private fun describePickedUri(context: android.content.Context, uri: Uri): PendingAttachmentUi {
    var name = uri.lastPathSegment?.substringAfterLast('/') ?: "file"
    var size = 0L
    runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIdx >= 0) cursor.getString(nameIdx)?.let { name = it }
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
            }
        }
    }
    val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
    return PendingAttachmentUi(uri = uri, name = name, mime = mime, size = size)
}

@Composable
private fun PendingAttachmentChip(item: PendingAttachmentUi, onRemove: () -> Unit) {
    Box {
        Surface(
            color = MuseTones.fill,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.heightIn(min = 56.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (item.isImage) {
                    AsyncImage(
                        model = item.uri,
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                } else {
                    Box(
                        modifier = Modifier.size(44.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Outlined.InsertDriveFile,
                            contentDescription = null,
                            tint = ChatColors.secondaryText,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                Column(modifier = Modifier.widthIn(max = 150.dp)) {
                    Text(
                        text = item.name,
                        fontSize = 13.sp,
                        color = ChatColors.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (item.size > 0) {
                        Text(
                            text = formatFileSize(item.size),
                            fontSize = 11.5.sp,
                            color = ChatColors.secondaryText,
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(22.dp)
                .clip(CircleShape)
                .background(ChatColors.userBubble)
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.Close,
                contentDescription = stringResource(R.string.nm_server_remove_attachment),
                tint = ChatColors.onUserBubble,
                modifier = Modifier.size(13.dp),
            )
        }
    }
}

private fun formatElapsed(ms: Long): String {
    val totalSec = (ms / 1000).toInt()
    return "%d:%02d".format(totalSec / 60, totalSec % 60)
}

private fun formatFileSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "%.0f KB".format(bytes / 1024.0)
    else -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HermesEventItem(
    event: HermesTimelineEvent,
    onApprove: (id: String, scopeChoice: String) -> Unit,
    onDeny: (id: String) -> Unit,
    onAnswerQuestion: (id: String, option: String) -> Unit = { _, _ -> },
    onEditUser: (String) -> Unit = {},
    onRetryUser: (HermesTimelineEvent.User) -> Unit = {},
) {
    val clipboard = LocalClipboardManager.current
    when (event) {
        is HermesTimelineEvent.User -> {
            var menu by remember(event.id) { mutableStateOf(false) }
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                event.files.forEach { attachment ->
                    HermesAttachmentView(attachment = attachment, alignEnd = true)
                }
                if (event.text.isNotBlank()) {
                    Box {
                        Surface(
                            // Muse-original user bubble: dark maroon, white ink.
                            color = Color(0xFF571E24),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .widthIn(max = 316.dp)
                                .combinedClickable(
                                    onClick = {},
                                    onLongClick = { menu = true },
                                ),
                        ) {
                            Text(
                                text = event.text,
                                color = Color.White,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 16.5.sp,
                                    lineHeight = 23.sp,
                                ),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            )
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.chat_longpress_copy)) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                                },
                                onClick = {
                                    menu = false
                                    clipboard.setText(AnnotatedString(event.text))
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.chat_longpress_edit)) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Edit, contentDescription = null)
                                },
                                onClick = { menu = false; onEditUser(event.text) },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.chat_longpress_retry)) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Replay, contentDescription = null)
                                },
                                onClick = { menu = false; onRetryUser(event) },
                            )
                        }
                    }
                    LinkPreviewCard(text = event.text)
                }
                MessageTimestamp(ts = event.ts)
            }
        }
        is HermesTimelineEvent.Assistant -> {
            if (event.text.isBlank() && event.reasoning.isBlank() && event.files.isEmpty()) return
            var menu by remember(event.id) { mutableStateOf(false) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
                    .pointerInput(event.id) {
                        detectTapGestures(
                            onLongPress = { if (event.text.isNotBlank()) menu = true },
                        )
                    },
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (event.reasoning.isNotBlank()) {
                    ReasoningFold(reasoning = event.reasoning, initiallyExpanded = false)
                }
                if (event.text.isNotBlank()) {
                    Box {
                        // Muse-original assistant bubble: dark grey (#1C1C1E
                        // in dark theme), full width, generous padding.
                        Surface(
                            color = ChatColors.assistantBubble,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                                StreamingMarkdownText(content = event.text, isStreaming = false)
                            }
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.chat_longpress_copy)) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = null)
                                },
                                onClick = {
                                    menu = false
                                    clipboard.setText(AnnotatedString(event.text))
                                },
                            )
                        }
                    }
                    LinkPreviewCard(text = event.text)
                }
                event.files.forEach { attachment ->
                    HermesAttachmentView(attachment = attachment, alignEnd = false)
                }
                MessageTimestamp(ts = event.ts)
            }
        }
        is HermesTimelineEvent.Tool -> {
            // Filtered out from main chat timeline; displayed in AgentProfileScreen Tab 1.
        }
        is HermesTimelineEvent.Approval -> {
            ApprovalCard(event = event, onApprove = onApprove, onDeny = onDeny)
        }
        is HermesTimelineEvent.Notice -> {
            Surface(
                color = if (event.level == "error") {
                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                } else {
                    MuseTones.surface
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = event.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (event.level == "error") MaterialTheme.colorScheme.onErrorContainer else ChatColors.secondaryText,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
        is HermesTimelineEvent.Question -> {
            QuestionCard(
                event = event,
                onAnswer = { option -> onAnswerQuestion(event.id, option) },
            )
        }
        is HermesTimelineEvent.Hold -> {
            Surface(
                color = MuseTones.surface,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "${event.tool}: ${event.reason.ifBlank { event.status }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChatColors.secondaryText,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
        is HermesTimelineEvent.Artifact -> {
            HermesAttachmentView(
                attachment = HermesAttachment(
                    path = event.path,
                    name = event.name.ifBlank { event.path.substringAfterLast('/') },
                ),
                alignEnd = false,
            )
        }
    }
}

@Composable
private fun MessageTimestamp(ts: String) {
    val millis = parseIsoMillis(ts) ?: return
    Text(
        text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(millis)),
        fontSize = 11.sp,
        color = ChatColors.secondaryText.copy(alpha = 0.75f),
    )
}

@Composable
private fun QuestionCard(
    event: HermesTimelineEvent.Question,
    onAnswer: (String) -> Unit,
) {
    Column(
        modifier = Modifier.widthIn(max = 336.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            color = MuseTones.bubble,
            shape = RoundedCornerShape(18.dp),
        ) {
            Text(
                text = event.text,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 16.5.sp,
                    lineHeight = 23.sp,
                ),
                color = ChatColors.primaryText,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            )
        }
        event.options.forEach { option ->
            val selected = !event.isPending && event.answer == option
            val dimmed = !event.isPending && !selected
            val borderColor = ChatColors.secondaryText.copy(alpha = if (dimmed) 0.35f else 0.7f)
            Surface(
                color = if (selected) MuseTones.fill else Color.Transparent,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        drawRoundRect(
                            color = borderColor,
                            cornerRadius = CornerRadius(14.dp.toPx()),
                            style = Stroke(
                                width = 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(
                                    floatArrayOf(6.dp.toPx(), 4.dp.toPx()),
                                ),
                            ),
                        )
                    }
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = event.isPending) { onAnswer(option) },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                ) {
                    Text(
                        text = option,
                        fontSize = 15.sp,
                        color = ChatColors.primaryText.copy(alpha = if (dimmed) 0.5f else 1f),
                        modifier = Modifier.weight(1f),
                    )
                    if (selected) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = null,
                            tint = MuseTones.action,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
        MessageTimestamp(ts = event.ts)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HermesQueuedBubble(
    queued: HermesQueuedMessage,
    onCancel: () -> Unit,
) {
    var menu by remember(queued.id) { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val borderColor = ChatColors.secondaryText.copy(alpha = 0.6f)
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        queued.files.forEach { attachment ->
            HermesAttachmentView(attachment = attachment, alignEnd = true)
        }
        Box {
            Surface(
                color = Color.Transparent,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .widthIn(max = 316.dp)
                    .drawBehind {
                        drawRoundRect(
                            color = borderColor,
                            cornerRadius = CornerRadius(18.dp.toPx()),
                            style = Stroke(
                                width = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(
                                    floatArrayOf(6.dp.toPx(), 4.dp.toPx()),
                                ),
                            ),
                        )
                    }
                    .combinedClickable(
                        onClick = {},
                        onLongClick = { menu = true },
                    ),
            ) {
                Text(
                    text = queued.text.ifBlank { queued.files.joinToString { it.name } },
                    color = ChatColors.secondaryText,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 16.5.sp,
                        lineHeight = 23.sp,
                    ),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.chat_longpress_copy)) },
                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                    onClick = {
                        menu = false
                        clipboard.setText(AnnotatedString(queued.text))
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.delete)) },
                    leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                    onClick = { menu = false; onCancel() },
                )
            }
        }
        Text(
            text = stringResource(R.string.nm_server_queued) + " · " +
                SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(queued.tsMillis)),
            fontSize = 11.sp,
            color = ChatColors.secondaryText.copy(alpha = 0.75f),
        )
    }
}

/** Image thumbnail, audio card or file card for one workspace attachment. */
@Composable
private fun HermesAttachmentView(attachment: HermesAttachment, alignEnd: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showFullImage by remember(attachment.path) { mutableStateOf(false) }
    val url = remember(attachment.path) { HermesServerStore.fileUrl(attachment.path) }
    val auth = remember(attachment.path) { HermesServerStore.fileAuthHeader() }

    fun openFile() {
        scope.launch {
            runCatching {
                val bytes = HermesServerStore.downloadAttachment(attachment)
                val dir = File(context.cacheDir, "shared/hermes-attachments")
                val safeName = attachment.name.replace(Regex("[^A-Za-z0-9._-]"), "_")
                    .ifBlank { "file" }
                val target = File(dir, safeName)
                withContext(Dispatchers.IO) {
                    dir.mkdirs()
                    target.writeBytes(bytes)
                }
                val uri = FileProvider.getUriForFile(
                    context,
                    context.packageName + ".fileprovider",
                    target,
                )
                val mime = attachment.mime.ifBlank {
                    android.webkit.MimeTypeMap.getSingleton()
                        .getMimeTypeFromExtension(
                            attachment.name.substringAfterLast('.', "").lowercase(),
                        ) ?: "*/*"
                }
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, mime)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(intent)
            }.onFailure {
                Toast.makeText(context, it.message ?: "Could not open file", Toast.LENGTH_SHORT)
                    .show()
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (alignEnd) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        when {
            attachment.isImage -> {
                val request = remember(url, auth) {
                    ImageRequest.Builder(context)
                        .data(url)
                        .apply { if (auth.isNotEmpty()) addHeader("Authorization", auth) }
                        .crossfade(true)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = attachment.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .widthIn(max = 260.dp)
                        .heightIn(min = 120.dp, max = 320.dp)
                        .fillMaxWidth(0.72f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MuseTones.fill)
                        .clickable { showFullImage = true },
                )
                if (showFullImage) {
                    Dialog(onDismissRequest = { showFullImage = false }) {
                        AsyncImage(
                            model = request,
                            contentDescription = attachment.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showFullImage = false },
                        )
                    }
                }
            }
            attachment.isAudio -> AudioAttachmentCard(attachment = attachment)
            else -> {
                Surface(
                    color = MuseTones.surface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .widthIn(max = 300.dp)
                        .clickable { openFile() },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            Icons.Outlined.InsertDriveFile,
                            contentDescription = null,
                            tint = MuseTones.action,
                            modifier = Modifier.size(26.dp),
                        )
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                text = attachment.name,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = ChatColors.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (attachment.size > 0) {
                                Text(
                                    text = formatFileSize(attachment.size),
                                    fontSize = 12.sp,
                                    color = ChatColors.secondaryText,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioAttachmentCard(attachment: HermesAttachment) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var player by remember(attachment.path) { mutableStateOf<MediaPlayer?>(null) }
    var playing by remember(attachment.path) { mutableStateOf(false) }
    var loading by remember(attachment.path) { mutableStateOf(false) }
    androidx.compose.runtime.DisposableEffect(attachment.path) {
        onDispose {
            runCatching { player?.release() }
            player = null
        }
    }
    Surface(
        color = MuseTones.surface,
        shape = RoundedCornerShape(999.dp),
        modifier = Modifier.widthIn(max = 300.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = ChatColors.userBubble,
                modifier = Modifier
                    .size(36.dp)
                    .clickable(enabled = !loading) {
                        val current = player
                        if (current != null) {
                            if (playing) {
                                current.pause()
                                playing = false
                            } else {
                                current.start()
                                playing = true
                            }
                        } else {
                            loading = true
                            scope.launch {
                                runCatching {
                                    val bytes = HermesServerStore.downloadAttachment(attachment)
                                    val dir = File(context.cacheDir, "shared/hermes-attachments")
                                    val safeName = attachment.name
                                        .replace(Regex("[^A-Za-z0-9._-]"), "_")
                                        .ifBlank { "voice.m4a" }
                                    val target = File(dir, safeName)
                                    withContext(Dispatchers.IO) {
                                        dir.mkdirs()
                                        target.writeBytes(bytes)
                                    }
                                    MediaPlayer().apply {
                                        setDataSource(target.absolutePath)
                                        setOnCompletionListener { playing = false }
                                        prepare()
                                        start()
                                    }
                                }.onSuccess {
                                    player = it
                                    playing = true
                                }.onFailure {
                                    Toast.makeText(
                                        context,
                                        it.message ?: "Could not play audio",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                                loading = false
                            }
                        }
                    },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = ChatColors.onUserBubble,
                        )
                    } else {
                        Icon(
                            if (playing) Icons.Filled.StopCircle else Icons.Filled.PlayArrow,
                            contentDescription = attachment.name,
                            tint = ChatColors.onUserBubble,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
            Icon(
                Icons.Outlined.Audiotrack,
                contentDescription = null,
                tint = ChatColors.secondaryText,
                modifier = Modifier.size(18.dp),
            )
            Column {
                Text(
                    text = attachment.name,
                    fontSize = 13.5.sp,
                    color = ChatColors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 180.dp),
                )
                if (attachment.size > 0) {
                    Text(
                        text = formatFileSize(attachment.size),
                        fontSize = 11.5.sp,
                        color = ChatColors.secondaryText,
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Link preview: first URL in the message, OpenGraph title/description/image,
// fetched once per URL and cached for the process.

private data class LinkPreviewData(
    val url: String,
    val domain: String,
    val title: String,
    val description: String,
    val imageUrl: String,
)

private object LinkPreviewCache {
    private val cache = mutableMapOf<String, LinkPreviewData?>()
    fun get(url: String): LinkPreviewData? = synchronized(cache) { cache[url] }
    fun has(url: String): Boolean = synchronized(cache) { cache.containsKey(url) }
    fun put(url: String, value: LinkPreviewData?) {
        synchronized(cache) { cache[url] = value }
    }
}

private val URL_REGEX = Regex("https?://[^\\s<>()\\[\\]{}]+")

private fun firstUrlIn(text: String): String? =
    URL_REGEX.find(text)?.value?.trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '"', '\'')

@Composable
private fun LinkPreviewCard(text: String) {
    val url = remember(text) { firstUrlIn(text) } ?: return
    val context = LocalContext.current
    val preview by produceState<LinkPreviewData?>(initialValue = LinkPreviewCache.get(url), url) {
        if (LinkPreviewCache.has(url)) {
            value = LinkPreviewCache.get(url)
        } else {
            val fetched = withContext(Dispatchers.IO) { fetchLinkPreview(url) }
            LinkPreviewCache.put(url, fetched)
            value = fetched
        }
    }
    val data = preview ?: return
    Surface(
        color = MuseTones.surface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .widthIn(max = 336.dp)
            .border(1.dp, MuseTones.hairline, RoundedCornerShape(14.dp))
            .clickable {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(data.url)))
                }
            },
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        Icons.Outlined.Link,
                        contentDescription = null,
                        tint = ChatColors.secondaryText,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = data.domain.uppercase(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ChatColors.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (data.title.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = data.title,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = ChatColors.primaryText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (data.description.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = data.description,
                        fontSize = 13.sp,
                        color = ChatColors.secondaryText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (data.imageUrl.isNotBlank()) {
                AsyncImage(
                    model = data.imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MuseTones.fill),
                )
            }
        }
    }
}

private fun fetchLinkPreview(url: String): LinkPreviewData? {
    val parsed = runCatching { URL(url) }.getOrNull() ?: return null
    val host = parsed.host.lowercase()
    // Never fetch loopback/private addresses from a message link.
    if (host == "localhost" || host.endsWith(".local") ||
        Regex("^(127\\.|10\\.|192\\.168\\.|172\\.(1[6-9]|2\\d|3[01])\\.|0\\.)").containsMatchIn(host)
    ) {
        return null
    }
    return runCatching {
        val conn = parsed.openConnection() as HttpURLConnection
        conn.connectTimeout = 4_000
        conn.readTimeout = 4_000
        conn.instanceFollowRedirects = true
        conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) nanoMuse link preview")
        conn.setRequestProperty("Accept", "text/html")
        val html = conn.inputStream.use { input ->
            val buffer = ByteArray(262_144)
            var total = 0
            while (total < buffer.size) {
                val read = input.read(buffer, total, buffer.size - total)
                if (read < 0) break
                total += read
            }
            String(buffer, 0, total, Charsets.UTF_8)
        }
        fun meta(property: String): String {
            val patterns = listOf(
                Regex(
                    "<meta[^>]+(?:property|name)=[\'\"]" + Regex.escape(property) +
                        "[\'\"][^>]+content=[\'\"]([^\'\"]*)[\'\"]",
                    RegexOption.IGNORE_CASE,
                ),
                Regex(
                    "<meta[^>]+content=[\'\"]([^\'\"]*)[\'\"][^>]+(?:property|name)=[\'\"]" +
                        Regex.escape(property) + "[\'\"]",
                    RegexOption.IGNORE_CASE,
                ),
            )
            for (pattern in patterns) {
                pattern.find(html)?.groupValues?.get(1)?.let {
                    return decodeHtmlEntities(it).trim()
                }
            }
            return ""
        }
        val title = meta("og:title").ifBlank {
            Regex("<title[^>]*>([^<]*)</title>", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.get(1)?.let { decodeHtmlEntities(it).trim() }
                .orEmpty()
        }
        val description = meta("og:description").ifBlank { meta("description") }
        var image = meta("og:image")
        if (image.startsWith("//")) image = parsed.protocol + ":" + image
        if (image.startsWith("/")) image = parsed.protocol + "://" + parsed.host + image
        if (title.isBlank() && description.isBlank()) {
            LinkPreviewData(url, host, host, "", "")
        } else {
            LinkPreviewData(url, host, title, description, image)
        }
    }.getOrNull()
}

private fun decodeHtmlEntities(raw: String): String = raw
    .replace("&amp;", "&")
    .replace("&quot;", "\"")
    .replace("&#39;", "'")
    .replace("&apos;", "'")
    .replace("&lt;", "<")
    .replace("&gt;", ">")
    .replace("&nbsp;", " ")

@Composable
private fun HermesStreamingBubble(stream: HermesStream) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (stream.reasoning.isNotBlank()) {
            ReasoningFold(reasoning = stream.reasoning, initiallyExpanded = !stream.ended && stream.text.isBlank())
        }
        // Streaming text grows inside the same assistant bubble it will
        // settle in, so the turn does not jump when it finalises.
        Surface(
            color = ChatColors.assistantBubble,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                if (stream.text.isNotBlank()) {
                    StreamingMarkdownText(content = stream.text, isStreaming = !stream.ended)
                } else {
                    TypingDotsRow()
                }
            }
        }
    }
}

@Composable
private fun HermesTypingIndicatorBubble() {
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Surface(
            color = ChatColors.assistantBubble,
            shape = RoundedCornerShape(20.dp),
        ) {
            Box(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                TypingDotsRow()
            }
        }
    }
}

@Composable
private fun TypingDotsRow() {
    val transition = rememberInfiniteTransition(label = "typingDots")
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 0 until 3) {
            val alpha by transition.animateFloat(
                initialValue = 0.28f,
                targetValue = 0.92f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 520, delayMillis = i * 160),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "dot$i",
            )
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(ChatColors.secondaryText.copy(alpha = alpha)),
            )
        }
    }
}

@Composable
private fun ReasoningFold(reasoning: String, initiallyExpanded: Boolean) {
    var expanded by remember(initiallyExpanded) { mutableStateOf(initiallyExpanded) }
    Surface(
        color = MuseTones.surface.copy(alpha = 0.7f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { expanded = !expanded },
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.nm_server_thinking),
                    style = MaterialTheme.typography.labelMedium,
                    color = ChatColors.secondaryText,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = ChatColors.secondaryText,
                    modifier = Modifier.size(16.dp),
                )
            }
            AnimatedVisibility(visible = expanded) {
                Text(
                    text = reasoning,
                    style = MaterialTheme.typography.bodySmall,
                    color = ChatColors.secondaryText,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun ApprovalCard(
    event: HermesTimelineEvent.Approval,
    onApprove: (id: String, scopeChoice: String) -> Unit,
    onDeny: (id: String) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = io.github.nanomuse.server.HermesToolText.clean(event.summary).ifBlank { event.tool },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            if (event.purpose.isNotBlank()) {
                Text(
                    text = event.purpose,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            (event.reasons + event.warnings).forEach { line ->
                Text(
                    text = "• $line",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                )
            }
            val approvalArgs = io.github.nanomuse.server.HermesToolText
                .parseArgs(event.argsJson).body
            if (approvalArgs.isNotBlank()) {
                Text(
                    text = approvalArgs,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                )
            }
            if (event.isPending) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { onApprove(event.id, event.grantOptions.firstOrNull() ?: "once") },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.nm_server_approval_allow_once))
                    }
                    OutlinedButton(
                        onClick = { onDeny(event.id) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.nm_server_approval_deny))
                    }
                }
            } else {
                Text(
                    text = if (event.status == "approved") {
                        stringResource(R.string.nm_server_approval_approved)
                    } else {
                        stringResource(R.string.nm_server_approval_denied)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
    }
}

private const val DIVIDER_GAP_MS = 15L * 60L * 1000L

private fun parseIsoMillis(ts: String?): Long? {
    if (ts.isNullOrBlank()) return null
    return runCatching { Instant.parse(ts).toEpochMilli() }.getOrNull()
}

private fun formatDividerIfNeeded(prevTs: String?, curTs: String?): String? {
    val cur = parseIsoMillis(curTs) ?: return null
    val prev = parseIsoMillis(prevTs)
    if (prev != null && (cur - prev) < DIVIDER_GAP_MS) return null
    val fmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
    return fmt.format(Date(cur)).uppercase(Locale.getDefault())
}
