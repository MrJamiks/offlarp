package com.jamik.offlarp

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

val Red = Color(0xFFE01832)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { App(this) }
    }
}

@Composable
private fun App(activity: ComponentActivity) {
    val context = LocalContext.current
    val source = remember { VideoSource(context.applicationContext) }
    val botSource = remember { TelegramBotSource(context.applicationContext) }
    val store = remember { Store(context.applicationContext) }
    val scope = rememberCoroutineScope()

    var showSplash by rememberSaveable { mutableStateOf(true) }
    var tab by rememberSaveable { mutableIntStateOf(1) }
    var version by rememberSaveable { mutableIntStateOf(0) }
    var jumpToLatestTrigger by rememberSaveable { mutableIntStateOf(0) }
    var all by remember { mutableStateOf<List<Video>?>(null) }

    var libScrollIndex by rememberSaveable { mutableIntStateOf(0) }
    var libScrollOffset by rememberSaveable { mutableIntStateOf(0) }

    var sessionRandomIds by remember { mutableStateOf<List<String>>(emptyList()) }

    var useTelegramBot by remember { mutableStateOf(store.useTelegramBot) }
    var botInput by remember { mutableStateOf(store.botTokenOrLink) }
    var botChatFilter by remember { mutableStateOf(store.botChatFilter) }
    var botStatus by remember { mutableStateOf<String?>(null) }

    var dark by remember { mutableStateOf(store.dark) }
    var order by remember { mutableIntStateOf(store.order) }
    var speed by remember { mutableFloatStateOf(store.speed) }
    var limit by remember { mutableIntStateOf(store.limitMinutes) }
    var hidden by remember { mutableStateOf(store.hidden) }
    var seconds by remember { mutableIntStateOf(store.secondsToday()) }
    var sleepMinutes by rememberSaveable { mutableIntStateOf(0) }
    var sleepAt by rememberSaveable { mutableLongStateOf(0L) }
    var sleeping by remember { mutableStateOf(false) }

    val mediaPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_VIDEO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val requestMediaPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            source.enableGalleryScan()
            version++
        }
    }

    LaunchedEffect(Unit) {
        if (!useTelegramBot && !source.hasConfiguredSource()) {
            val granted = ContextCompat.checkSelfPermission(context, mediaPermission) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                source.enableGalleryScan()
            } else {
                requestMediaPermission.launch(mediaPermission)
            }
        }
    }

    LaunchedEffect(version, useTelegramBot) {
        all = null
        all = withContext(Dispatchers.IO) {
            if (useTelegramBot) {
                val res = botSource.loadVideos(botInput, botChatFilter)
                res.fold(
                    onSuccess = { list ->
                        botStatus = "Загружено видео из бота: ${list.size}"
                        list
                    },
                    onFailure = { err ->
                        botStatus = "Ошибка: ${err.message ?: "не удалось получить видео"}"
                        source.load()
                    }
                )
            } else {
                source.load()
            }
        }
    }

    LaunchedEffect(sleepAt) {
        sleeping = false
        if (sleepAt > 0L) {
            delay((sleepAt - SystemClock.elapsedRealtime()).coerceAtLeast(0L))
            sleeping = true
        }
    }
    LaunchedEffect(dark, tab) {
        val clear = AndroidColor.TRANSPARENT
        val style = if (dark || tab == 1) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
        activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    var picked by rememberSaveable { mutableStateOf("") }

    val visibleBase = remember(all, hidden) {
        all.orEmpty().filter { it.uri.toString() !in hidden }
    }

    LaunchedEffect(visibleBase, order) {
        if (order == 2 && visibleBase.isNotEmpty()) {
            val currentIds = visibleBase.map { it.uri.toString() }
            val existingValid = sessionRandomIds.filter { it in currentIds }
            val missing = currentIds.filter { it !in existingValid }.shuffled()
            if (existingValid.size != currentIds.size) {
                sessionRandomIds = (existingValid + missing).shuffled()
            }
        }
    }

    val videos = remember(visibleBase, order, sessionRandomIds) {
        when (order) {
            1 -> visibleBase.sortedBy { it.name.lowercase() }
            2 -> {
                val mapById = visibleBase.associateBy { it.uri.toString() }
                val ordered = sessionRandomIds.mapNotNull { mapById[it] }
                val rest = visibleBase.filter { it.uri.toString() !in sessionRandomIds }
                ordered + rest
            }
            else -> visibleBase.sortedByDescending { it.modified }
        }
    }

    val feed = remember(videos, order, picked) {
        if (order != 3) videos else {
            val watched = store.watched
            videos.filter { it.uri.toString() !in watched || it.uri.toString() == picked }
        }
    }

    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            useTelegramBot = false
            store.useTelegramBot = false
            source.saveFolder(uri)
            sessionRandomIds = emptyList()
            version++
        }
    }
    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            useTelegramBot = false
            store.useTelegramBot = false
            source.saveFiles(uris)
            sessionRandomIds = emptyList()
            version++
        }
    }

    val colors = if (dark) {
        darkColorScheme(
            primary = Red,
            onPrimary = Color.White,
            background = Color(0xFF09090B),
            surface = Color(0xFF09090B),
            onBackground = Color(0xFFF4F4F6),
            onSurface = Color(0xFFF4F4F6)
        )
    } else {
        lightColorScheme(
            primary = Red,
            onPrimary = Color.White,
            background = Color(0xFFFAFAFC),
            surface = Color(0xFFFAFAFC),
            onBackground = Color(0xFF121216),
            onSurface = Color(0xFF121216)
        )
    }

    MaterialTheme(colorScheme = colors) {
        Surface(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize()) {
                Column {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        when {
                            all == null -> CircularProgressIndicator(
                                color = Red,
                                modifier = Modifier.align(Alignment.Center)
                            )
                            tab == 1 -> {
                                val blocked = when {
                                    sleeping -> "Время вышло, пора спать"
                                    limit > 0 && seconds >= limit * 60 -> "Лимит на сегодня исчерпан"
                                    else -> null
                                }
                                Box(Modifier.fillMaxSize().background(Color.Black)) {
                                    if (blocked != null) {
                                        Column(
                                            Modifier.align(Alignment.Center).padding(24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(14.dp)
                                        ) {
                                            Text(
                                                text = blocked,
                                                color = Color.White,
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (sleeping) {
                                                Button(
                                                    onClick = { sleepAt = 0L; sleepMinutes = 0 },
                                                    colors = ButtonDefaults.buttonColors(containerColor = Red),
                                                    shape = RoundedCornerShape(14.dp)
                                                ) {
                                                    Text("Продолжить просмотр")
                                                }
                                            }
                                        }
                                    } else if (feed.isEmpty()) {
                                        Column(
                                            Modifier.align(Alignment.Center).padding(28.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(14.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(72.dp)
                                                    .clip(RoundedCornerShape(22.dp))
                                                    .background(
                                                        Brush.linearGradient(
                                                            listOf(Color(0xFF5C0614), Color(0xFFFF334B))
                                                        )
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.PlayCircle,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(38.dp)
                                                )
                                            }
                                            Text(
                                                text = "Твоя офлайн-лента",
                                                color = Color.White,
                                                fontSize = 22.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Ролики от 0 до 3 минут • By Jamiks",
                                                color = Color.White.copy(alpha = 0.6f),
                                                fontSize = 14.sp
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Button(
                                                onClick = { pickFolder.launch(null) },
                                                colors = ButtonDefaults.buttonColors(containerColor = Red),
                                                shape = RoundedCornerShape(16.dp),
                                                modifier = Modifier.fillMaxWidth().height(50.dp)
                                            ) {
                                                Icon(Icons.Rounded.CreateNewFolder, contentDescription = null)
                                                Spacer(Modifier.width(8.dp))
                                                Text("Выбрать папку", fontWeight = FontWeight.Bold)
                                            }
                                            OutlinedButton(
                                                onClick = { pickFiles.launch(arrayOf("video/*")) },
                                                shape = RoundedCornerShape(16.dp),
                                                modifier = Modifier.fillMaxWidth().height(50.dp)
                                            ) {
                                                Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = Color.White)
                                                Spacer(Modifier.width(8.dp))
                                                Text("Выбрать файлы", color = Color.White)
                                            }
                                        }
                                    } else {
                                        androidx.compose.runtime.key(jumpToLatestTrigger, feed) {
                                            Feed(
                                                videos = feed,
                                                store = store,
                                                speed = speed,
                                                onSpeed = { speed = it; store.speed = it },
                                                onSecond = { seconds = store.secondsToday() }
                                            )
                                        }
                                    }
                                }
                            }
                            tab == 0 -> Library(
                                videos = videos,
                                savedScrollIndex = libScrollIndex,
                                savedScrollOffset = libScrollOffset,
                                onSaveScroll = { idx, off ->
                                    libScrollIndex = idx
                                    libScrollOffset = off
                                },
                                onOpen = {
                                    picked = it.uri.toString()
                                    store.lastUri = picked
                                    store.lastPosition = 0L
                                    tab = 1
                                },
                                onHide = {
                                    hidden = hidden + it.uri.toString()
                                    store.hidden = hidden
                                },
                                onDelete = { video ->
                                    scope.launch {
                                        val ok = withContext(Dispatchers.IO) { source.delete(video.uri) }
                                        if (ok) version++
                                        else Toast.makeText(context, "Не получилось удалить", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onFolder = { pickFolder.launch(null) },
                                onFiles = { pickFiles.launch(arrayOf("video/*")) }
                            )
                            else -> Settings(
                                dark = dark,
                                onDark = { dark = it; store.dark = it },
                                order = order,
                                onOrder = { newOrder ->
                                    order = newOrder
                                    store.order = newOrder
                                    if (newOrder == 2) {
                                        sessionRandomIds = visibleBase.map { it.uri.toString() }.shuffled()
                                    }
                                },
                                sleepMinutes = sleepMinutes,
                                onSleep = {
                                    sleepMinutes = it
                                    sleepAt = if (it == 0) 0L else SystemClock.elapsedRealtime() + it * 60_000L
                                },
                                limit = limit,
                                onLimit = { limit = it; store.limitMinutes = it },
                                videosToday = store.videosToday(),
                                secondsToday = seconds,
                                hiddenCount = hidden.size,
                                onRestore = { hidden = emptySet(); store.hidden = hidden },
                                onPickFolder = { pickFolder.launch(null) },
                                useTelegramBot = useTelegramBot,
                                botInput = botInput,
                                botChatFilter = botChatFilter,
                                botStatus = botStatus,
                                onSaveBot = { enabled, tokenLink, chatFilter ->
                                    useTelegramBot = enabled
                                    botInput = tokenLink
                                    botChatFilter = chatFilter
                                    store.useTelegramBot = enabled
                                    store.botTokenOrLink = tokenLink
                                    store.botChatFilter = chatFilter
                                },
                                onSyncBot = {
                                    sessionRandomIds = emptyList()
                                    version++
                                }
                            )
                        }
                    }

                    val navBg = if (dark || tab == 1) Color(0xFF0A0A0D) else Color.White
                    val navDivider = if (dark || tab == 1) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)
                    Column(modifier = Modifier.background(navBg)) {
                        HorizontalDivider(color = navDivider, thickness = 0.8.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceAround,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NavTab(
                                selected = tab == 0,
                                label = "Видео",
                                selectedIcon = Icons.Rounded.VideoLibrary,
                                unselectedIcon = Icons.Outlined.VideoLibrary,
                                darkSurface = dark || tab == 1,
                                onClick = { tab = 0 },
                                modifier = Modifier.weight(1f)
                            )
                            NavTab(
                                selected = tab == 1,
                                label = "Лента",
                                selectedIcon = Icons.Rounded.PlayCircle,
                                unselectedIcon = Icons.Outlined.PlayCircle,
                                darkSurface = dark || tab == 1,
                                onClick = {
                                    if (tab == 1) {
                                        store.lastUri = null
                                        store.lastPosition = 0L
                                        picked = ""
                                        order = 0
                                        store.order = 0
                                        jumpToLatestTrigger++
                                    } else {
                                        tab = 1
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            NavTab(
                                selected = tab == 2,
                                label = "Настройки",
                                selectedIcon = Icons.Rounded.Settings,
                                unselectedIcon = Icons.Outlined.Settings,
                                darkSurface = dark || tab == 1,
                                onClick = { tab = 2 },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                SplashOpening(
                    visible = showSplash,
                    onFinished = { showSplash = false }
                )
            }
        }
    }
}

@Composable
private fun NavTab(
    selected: Boolean,
    label: String,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    darkSurface: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeColor = Red
    val inactiveColor = if (darkSurface) Color.White.copy(alpha = 0.5f) else Color.Black.copy(alpha = 0.5f)
    val contentColor = if (selected) activeColor else inactiveColor

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(if (selected) Red.copy(alpha = 0.14f) else Color.Transparent)
                .padding(horizontal = 16.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (selected) selectedIcon else unselectedIcon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(22.dp)
            )
        }
        Text(
            text = label,
            color = contentColor,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}
