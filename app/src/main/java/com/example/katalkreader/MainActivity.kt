package com.example.katalkreader

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import android.graphics.Bitmap
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val scheme: ColorScheme =
                if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
            MaterialTheme(colorScheme = scheme) {
                Surface { App() }
            }
        }
    }
}

data class RoomSummary(
    val key: String,
    val name: String,
    val lastSender: String,
    val lastText: String,
    val lastTime: Long,
    val count: Int,
    val pinned: Boolean,
    val hidden: Boolean
)

@Composable
fun App() {
    val context = LocalContext.current
    var messages by remember { mutableStateOf(emptyList<Message>()) }
    var pinnedSet by remember { mutableStateOf(emptySet<String>()) }
    var hiddenSet by remember { mutableStateOf(emptySet<String>()) }
    var aliases by remember { mutableStateOf(emptyMap<String, String>()) }
    var accessEnabled by remember { mutableStateOf(false) }
    var batteryOk by remember { mutableStateOf(true) }
    var selectedKey by remember { mutableStateOf<String?>(null) }
    var selectedName by remember { mutableStateOf("") }
    val appScope = rememberCoroutineScope()

    fun refresh() {
        appScope.launch {
            // 기록 읽기(무거울 수 있음)는 백그라운드에서
            val msgs = withContext(Dispatchers.IO) { MessageStore.loadAll(context) }
            messages = msgs
            pinnedSet = RoomPrefs.pinned(context)
            hiddenSet = RoomPrefs.hidden(context)
            aliases = RoomPrefs.aliases(context)
            accessEnabled = isNotificationAccessEnabled(context)
            batteryOk = isBatteryOptimizationIgnored(context)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val key = selectedKey
    if (key == null) {
        RoomListScreen(
            messages = messages,
            pinnedSet = pinnedSet,
            hiddenSet = hiddenSet,
            aliases = aliases,
            accessEnabled = accessEnabled,
            batteryOk = batteryOk,
            onOpen = { k, n -> selectedKey = k; selectedName = n },
            onRefresh = { refresh() },
            onTogglePin = { k, v -> RoomPrefs.setPinned(context, k, v); refresh() },
            onToggleHide = { k, v -> RoomPrefs.setHidden(context, k, v); refresh() },
            onRename = { k, n -> RoomPrefs.setAlias(context, k, n); refresh() }
        )
    } else {
        BackHandler { selectedKey = null }
        RoomScreen(
            title = selectedName,
            messages = messages.filter { it.roomKey == key },
            onBack = { selectedKey = null }
        )
    }
}

private fun defaultRoomName(key: String, msgs: List<Message>): String {
    msgs.asReversed().firstOrNull { it.roomName.isNotBlank() }?.let { return it.roomName }
    val senders = msgs.map { it.sender }.distinct()
    if (senders.size == 1) return senders[0]
    return "오픈채팅 …" + key.substringAfterLast("_").takeLast(5)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomListScreen(
    messages: List<Message>,
    pinnedSet: Set<String>,
    hiddenSet: Set<String>,
    aliases: Map<String, String>,
    accessEnabled: Boolean,
    batteryOk: Boolean,
    onOpen: (String, String) -> Unit,
    onRefresh: () -> Unit,
    onTogglePin: (String, Boolean) -> Unit,
    onToggleHide: (String, Boolean) -> Unit,
    onRename: (String, String) -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var showHidden by remember { mutableStateOf(false) }
    var topMenuOpen by remember { mutableStateOf(false) }
    var showDebug by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var debugText by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<RoomSummary?>(null) }

    val scope = rememberCoroutineScope()
    var showUpdate by remember { mutableStateOf(false) }
    var updateBusy by remember { mutableStateOf(false) }
    var updateMsg by remember { mutableStateOf("") }
    var updateInfo by remember { mutableStateOf<Updater.Info?>(null) }
    var downloadProgress by remember { mutableStateOf(-1) }
    var downloadedFile by remember { mutableStateOf<File?>(null) }

    val allRooms = messages.groupBy { it.roomKey }.map { (k, msgs) ->
        val last = msgs.maxByOrNull { it.time }
        val name = aliases[k] ?: defaultRoomName(k, msgs)
        RoomSummary(
            key = k,
            name = name,
            lastSender = last?.sender.orEmpty(),
            lastText = last?.text?.ifBlank { "[이모티콘]" }.orEmpty(),
            lastTime = last?.time ?: 0L,
            count = msgs.size,
            pinned = k in pinnedSet,
            hidden = k in hiddenSet
        )
    }.sortedWith(
        compareByDescending<RoomSummary> { it.pinned }.thenByDescending { it.lastTime }
    )

    val hiddenCount = allRooms.count { it.hidden }
    val visibleRooms = allRooms
        .filter { showHidden || !it.hidden }
        .filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("카톡 리더") },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Filled.Refresh, contentDescription = "새로고침")
                    }
                    Box {
                        IconButton(onClick = { topMenuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "더보기")
                        }
                        DropdownMenu(
                            expanded = topMenuOpen,
                            onDismissRequest = { topMenuOpen = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("알림 원본 보기") },
                                onClick = {
                                    topMenuOpen = false
                                    debugText = DebugLog.read(context)
                                    showDebug = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("업데이트 확인") },
                                onClick = {
                                    topMenuOpen = false
                                    showUpdate = true
                                    updateBusy = true
                                    updateMsg = "확인 중…"
                                    updateInfo = null
                                    downloadProgress = -1
                                    downloadedFile = null
                                    scope.launch {
                                        val info = Updater.fetchLatest()
                                        val cur = Updater.currentVersion(context)
                                        updateBusy = false
                                        when {
                                            info == null ->
                                                updateMsg = "최신 버전 정보를 못 가져왔어요.\n인터넷 연결과 저장소 공개 여부를 확인해주세요."
                                            info.versionCode > cur -> {
                                                updateInfo = info
                                                updateMsg = "새 버전이 있어요!\n현재 $cur → 최신 ${info.versionCode}"
                                            }
                                            else ->
                                                updateMsg = "이미 최신 버전이에요. (버전 $cur)"
                                        }
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("기록 전체 삭제") },
                                onClick = { topMenuOpen = false; showClearConfirm = true }
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (showDebug) {
            AlertDialog(
                onDismissRequest = { showDebug = false },
                confirmButton = { TextButton(onClick = { showDebug = false }) { Text("닫기") } },
                title = { Text("최근 카톡 알림 원본") },
                text = {
                    SelectionContainer {
                        Text(
                            debugText,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.verticalScroll(rememberScrollState())
                        )
                    }
                }
            )
        }
        if (showClearConfirm) {
            AlertDialog(
                onDismissRequest = { showClearConfirm = false },
                confirmButton = {
                    TextButton(onClick = {
                        showClearConfirm = false
                        MessageStore.clear(context)
                        onRefresh()
                    }) { Text("삭제") }
                },
                dismissButton = {
                    TextButton(onClick = { showClearConfirm = false }) { Text("취소") }
                },
                title = { Text("기록 전체 삭제") },
                text = { Text("모아둔 메시지를 모두 지울까요? (고정/숨김/이름 설정은 유지돼요)") }
            )
        }
        if (showUpdate) {
            AlertDialog(
                onDismissRequest = { if (!updateBusy) showUpdate = false },
                title = { Text("업데이트") },
                text = {
                    Column {
                        Text(updateMsg)
                        if (downloadProgress in 0..100) {
                            Spacer(Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { downloadProgress / 100f },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text("$downloadProgress%")
                        }
                    }
                },
                confirmButton = {
                    val info = updateInfo
                    val file = downloadedFile
                    when {
                        file != null -> TextButton(onClick = { Updater.install(context, file) }) {
                            Text("설치")
                        }
                        info != null && !updateBusy -> TextButton(onClick = {
                            updateBusy = true
                            downloadProgress = 0
                            scope.launch {
                                val f = Updater.download(context, info.apkUrl) { p -> downloadProgress = p }
                                updateBusy = false
                                if (f != null) {
                                    downloadedFile = f
                                    updateMsg = "다운로드 완료!"
                                    if (!Updater.install(context, f)) {
                                        updateMsg = "설치하려면 '이 출처의 앱 설치 허용'을 켜주세요.\n설정을 열었어요. 허용 후 다시 '설치'를 눌러주세요."
                                    }
                                } else {
                                    updateMsg = "다운로드 실패. 다시 시도해주세요."
                                }
                            }
                        }) { Text("다운로드") }
                        else -> TextButton(onClick = { showUpdate = false }, enabled = !updateBusy) {
                            Text("닫기")
                        }
                    }
                },
                dismissButton = {
                    if (updateInfo != null || downloadedFile != null) {
                        TextButton(onClick = { showUpdate = false }, enabled = !updateBusy) { Text("닫기") }
                    }
                }
            )
        }
        renameTarget?.let { target ->
            var nameInput by remember(target.key) { mutableStateOf(target.name) }
            AlertDialog(
                onDismissRequest = { renameTarget = null },
                confirmButton = {
                    TextButton(onClick = {
                        onRename(target.key, nameInput)
                        renameTarget = null
                    }) { Text("저장") }
                },
                dismissButton = {
                    TextButton(onClick = { renameTarget = null }) { Text("취소") }
                },
                title = { Text("방 이름 바꾸기") },
                text = {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("이름") },
                        singleLine = true
                    )
                }
            )
        }

        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            if (!accessEnabled) PermissionBanner(context)
            if (!batteryOk) BatteryBanner(context)

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("방 이름 검색") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
            )

            if (hiddenCount > 0) {
                TextButton(
                    onClick = { showHidden = !showHidden },
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Text(if (showHidden) "숨긴 방 가리기" else "숨긴 방 보기 ($hiddenCount)")
                }
            }

            if (visibleRooms.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "아직 모인 방이 없어요.\n알림 접근을 켜고 카톡을 받아보세요.",
                        modifier = Modifier.padding(24.dp)
                    )
                }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(visibleRooms, key = { it.key }) { r ->
                        RoomRow(
                            room = r,
                            onOpen = { onOpen(r.key, r.name) },
                            onTogglePin = { onTogglePin(r.key, !r.pinned) },
                            onToggleHide = { onToggleHide(r.key, !r.hidden) },
                            onRename = { renameTarget = r }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RoomRow(
    room: RoomSummary,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleHide: () -> Unit,
    onRename: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onOpen() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(room.lastSender, 44.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (room.pinned) {
                    Text("📌", modifier = Modifier.padding(end = 4.dp))
                }
                Text(
                    room.name,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(formatTime(room.lastTime), style = MaterialTheme.typography.labelSmall)
            }
            Spacer(Modifier.height(2.dp))
            Text(
                room.lastText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "메뉴")
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("이름 바꾸기") },
                    onClick = { menuOpen = false; onRename() }
                )
                DropdownMenuItem(
                    text = { Text(if (room.pinned) "상단고정 해제" else "상단고정") },
                    onClick = { menuOpen = false; onTogglePin() }
                )
                DropdownMenuItem(
                    text = { Text(if (room.hidden) "숨김 해제" else "숨기기") },
                    onClick = { menuOpen = false; onToggleHide() }
                )
            }
        }
    }
    HorizontalDivider()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomScreen(
    title: String,
    messages: List<Message>,
    onBack: () -> Unit
) {
    var searchOpen by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var galleryMode by remember { mutableStateOf(false) }
    var zoomPath by remember { mutableStateOf<String?>(null) }

    val ordered = remember(messages) { messages.sortedBy { it.time } }
    val filtered = if (search.isBlank()) ordered
    else ordered.filter {
        it.text.contains(search, ignoreCase = true) || it.sender.contains(search, ignoreCase = true)
    }
    val images = remember(ordered) { ordered.filter { it.imagePath.isNotBlank() }.asReversed() }

    val listState = rememberLazyListState()
    LaunchedEffect(ordered.size, searchOpen, galleryMode) {
        if (!galleryMode && search.isBlank() && ordered.isNotEmpty()) {
            listState.scrollToItem(ordered.size - 1)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로")
                    }
                },
                actions = {
                    IconButton(onClick = { galleryMode = !galleryMode }) {
                        Text(if (galleryMode) "💬" else "🖼️")
                    }
                    if (!galleryMode) {
                        IconButton(onClick = {
                            searchOpen = !searchOpen
                            if (!searchOpen) search = ""
                        }) {
                            Icon(
                                if (searchOpen) Icons.Filled.Close else Icons.Filled.Search,
                                contentDescription = "검색"
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            when {
                galleryMode -> {
                    if (images.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("이 방에 사진이 없어요.")
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            gridItems(images) { m ->
                                val thumb = rememberImage(m.imagePath, 320)
                                Box(
                                    Modifier
                                        .aspectRatio(1f)
                                        .padding(2.dp)
                                        .clickable { zoomPath = m.imagePath }
                                ) {
                                    if (thumb != null) {
                                        Image(
                                            bitmap = thumb,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    if (searchOpen) {
                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            label = { Text("이 방에서 검색") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp)
                        )
                    }
                    if (filtered.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(if (search.isBlank()) "메시지가 없어요." else "검색 결과가 없어요.")
                        }
                    } else {
                        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                            items(filtered) { m ->
                                MessageBubble(m, onImageClick = { zoomPath = it })
                            }
                        }
                    }
                }
            }
        }
    }

    zoomPath?.let { path ->
        ZoomImageDialog(path) { zoomPath = null }
    }
}

@Composable
fun ZoomImageDialog(path: String, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val bmp = rememberImage(path, 1600)
        var scale by remember { mutableStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(onTap = { onDismiss() })
                        }
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                scale = (scale * zoom).coerceIn(1f, 5f)
                                offset = if (scale <= 1f) Offset.Zero else offset + pan
                            }
                        }
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }
                )
            }
            Text(
                "탭하면 닫기 · 두 손가락으로 확대",
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
            )
        }
    }
}

@Composable
fun MessageBubble(m: Message, onImageClick: (String) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.Top
    ) {
        Avatar(m.sender, 40.dp)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                m.sender,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                val emoticon = rememberImage(m.imagePath, 480)
                if (emoticon != null) {
                    Image(
                        bitmap = emoticon,
                        contentDescription = "이미지",
                        modifier = Modifier
                            .size(140.dp)
                            .clickable { onImageClick(m.imagePath) }
                    )
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.widthIn(max = 260.dp)
                    ) {
                        Text(
                            m.text.ifBlank { "[이모티콘]" },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                Text(formatClock(m.time), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
fun Avatar(sender: String, size: Dp) {
    val context = LocalContext.current
    val image = remember(sender) {
        AvatarStore.path(context, sender)?.let { p ->
            runCatching { BitmapFactory.decodeFile(p)?.asImageBitmap() }.getOrNull()
        }
    }
    if (image != null) {
        Image(
            bitmap = image,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
        )
    } else {
        Box(
            Modifier
                .size(size)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                sender.take(1),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun rememberImage(path: String, reqPx: Int) = remember(path, reqPx) {
    decodeSampled(path, reqPx)?.asImageBitmap()
}

/** 큰 사진도 메모리 터지지 않게 요청 크기에 맞춰 축소 디코딩한다. */
private fun decodeSampled(path: String, reqPx: Int): Bitmap? {
    if (path.isBlank()) return null
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sample = 1
        while (maxDim / sample > reqPx) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(path, opts)
    }.getOrNull()
}

@Composable
fun PermissionBanner(context: Context) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("알림 접근 권한이 꺼져 있어요.", modifier = Modifier.weight(1f))
            Button(onClick = {
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }) { Text("설정 열기") }
        }
    }
}

@Composable
fun BatteryBanner(context: Context) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("절전에 꺼지지 않도록 배터리 최적화를 꺼주세요.", modifier = Modifier.weight(1f))
            Button(onClick = {
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(Uri.parse("package:" + context.packageName))
                runCatching { context.startActivity(intent) }
                    .onFailure {
                        context.startActivity(
                            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                        )
                    }
            }) { Text("끄기") }
        }
    }
}

private fun formatTime(t: Long): String =
    SimpleDateFormat("MM/dd HH:mm", Locale.getDefault()).format(Date(t))

private fun formatClock(t: Long): String =
    SimpleDateFormat("a h:mm", Locale.KOREAN).format(Date(t))

fun isNotificationAccessEnabled(context: Context): Boolean {
    val listeners = Settings.Secure.getString(
        context.contentResolver,
        "enabled_notification_listeners"
    ) ?: return false
    return listeners.contains(context.packageName)
}

fun isBatteryOptimizationIgnored(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}
