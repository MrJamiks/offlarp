package com.jamik.offlarp

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.util.LruCache
import android.view.LayoutInflater
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private data class HudState(
    val isBrightness: Boolean,
    val level: Float
)

private val scrubFrameCache = LruCache<String, Bitmap>(48)
private val speedOptions = listOf(0.5f, 1f, 1.5f, 2f)

@Composable
fun Feed(videos: List<Video>, store: Store, speed: Float, onSpeed: (Float) -> Unit, onSecond: () -> Unit) {
    key(videos) {
        val start = remember { videos.indexOfFirst { it.uri.toString() == store.lastUri }.coerceAtLeast(0) }
        val pager = rememberPagerState(initialPage = start) { videos.size }
        var muted by remember { mutableStateOf(false) }
        var boostPercent by remember { mutableIntStateOf(0) }
        var cleanScreen by remember { mutableStateOf(false) }
        var speedPickerOpen by remember { mutableStateOf(false) }
        var previewSpeed by remember { mutableFloatStateOf(speed) }
        val currentSpeed by androidx.compose.runtime.rememberUpdatedState(speed)
        val currentOnSpeed by androidx.compose.runtime.rememberUpdatedState(onSpeed)

        Box(Modifier.fillMaxSize()) {
            VerticalPager(
                state = pager,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1,
                key = { videos[it].uri.toString() }
            ) { page ->
                VideoPage(
                    video = videos[page],
                    active = pager.settledPage == page,
                    store = store,
                    speed = speed,
                    muted = muted,
                    onToggleMute = { muted = !muted },
                    boostPercent = boostPercent,
                    onBoostChange = { boostPercent = it },
                    cleanScreen = cleanScreen,
                    onSecond = onSecond
                )
            }

            // Верхняя плавающая панель: скорость (тап — цикл, удержание + свайп — выбор и автозакрытие при отпускании) и глазок
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedVisibility(visible = !cleanScreen, enter = fadeIn(), exit = fadeOut()) {
                    val shownSpeed = if (speedPickerOpen) previewSpeed else speed
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (speedPickerOpen) Color(0xFFE01832).copy(alpha = 0.28f)
                                else Color.Black.copy(alpha = 0.52f)
                            )
                            .border(
                                1.dp,
                                if (speedPickerOpen || speed != 1f) Color(0xFFFF334B).copy(alpha = 0.8f)
                                else Color.White.copy(alpha = 0.18f),
                                RoundedCornerShape(50)
                            )
                            .pointerInput(Unit) {
                                androidx.compose.foundation.gestures.awaitEachGesture {
                                    val down = androidx.compose.foundation.gestures.awaitFirstDown(requireUnconsumed = false)
                                    val startY = down.position.y
                                    var totalDy = 0f
                                    var longMode = false
                                    var activeSpeed = currentSpeed
                                    val pressTime = System.currentTimeMillis()

                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                                        if (change == null || !change.pressed) {
                                            if (longMode) {
                                                currentOnSpeed(activeSpeed)
                                                speedPickerOpen = false
                                            } else {
                                                val idx = speedOptions.indexOfFirst { kotlin.math.abs(it - currentSpeed) < 0.05f }
                                                val nextIdx = if (idx < 0) 1 else (idx + 1) % speedOptions.size
                                                currentOnSpeed(speedOptions[nextIdx])
                                            }
                                            break
                                        }
                                        totalDy = change.position.y - startY
                                        if (!longMode && (System.currentTimeMillis() - pressTime >= 220L || kotlin.math.abs(totalDy) > 14f)) {
                                            longMode = true
                                            previewSpeed = currentSpeed
                                            speedPickerOpen = true
                                        }
                                        if (longMode) {
                                            change.consume()
                                            val baseIdx = speedOptions.indexOfFirst { kotlin.math.abs(it - currentSpeed) < 0.05f }.coerceAtLeast(1)
                                            val step = (totalDy / 48f).toInt()
                                            val targetIdx = (baseIdx + step).coerceIn(0, speedOptions.lastIndex)
                                            activeSpeed = speedOptions[targetIdx]
                                            previewSpeed = activeSpeed
                                        }
                                    }
                                }
                            }
                            .padding(horizontal = 15.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = "${shownSpeed}x",
                            color = if (speedPickerOpen || shownSpeed != 1f) Color(0xFFFF4D63) else Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Кнопка "Чистый экран": при активации загорается красным
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (cleanScreen) Color(0xFFE01832).copy(alpha = 0.28f)
                            else Color.Black.copy(alpha = 0.52f)
                        )
                        .border(
                            1.2.dp,
                            if (cleanScreen) Color(0xFFFF334B) else Color.White.copy(alpha = 0.18f),
                            CircleShape
                        )
                        .clickable { cleanScreen = !cleanScreen },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (cleanScreen) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = "Чистый экран",
                        tint = if (cleanScreen) Color(0xFFFF334B) else Color.White.copy(alpha = 0.95f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Выпадающее меню выбора скорости (автоматически исчезает при отпускании пальца)
            AnimatedVisibility(
                visible = speedPickerOpen,
                enter = scaleIn(initialScale = 0.9f) + fadeIn(),
                exit = scaleOut(targetScale = 0.9f) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 56.dp, end = 58.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xEB121216))
                        .border(1.dp, Color(0xFFFF334B).copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                        .padding(6.dp)
                ) {
                    speedOptions.forEach { opt ->
                        val selected = kotlin.math.abs(opt - previewSpeed) < 0.05f
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .width(68.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) Color(0xFFE01832) else Color.Transparent)
                                .padding(vertical = 8.dp)
                        ) {
                            Text(
                                text = "${opt}x",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoPage(
    video: Video,
    active: Boolean,
    store: Store,
    speed: Float,
    muted: Boolean,
    onToggleMute: () -> Unit,
    boostPercent: Int,
    onBoostChange: (Int) -> Unit,
    cleanScreen: Boolean,
    onSecond: () -> Unit
) {
    val context = LocalContext.current
    val id = video.uri.toString()
    var holdingPause by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var durationMs by remember { mutableLongStateOf(video.durationMs) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }
    var scrubPreview by remember { mutableStateOf<Bitmap?>(null) }
    var hud by remember { mutableStateOf<HudState?>(null) }
    var mutePulse by remember { mutableIntStateOf(0) }
    var showMuteOverlay by remember { mutableStateOf(false) }

    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val visible = lifecycle.isAtLeast(Lifecycle.State.RESUMED)

    val player = remember(id) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            setMediaItem(MediaItem.fromUri(video.uri))
            if (store.lastUri == id && store.lastPosition > 0L) {
                seekTo(store.lastPosition)
            }
            prepare()
        }
    }

    val enhancer = remember(player) {
        runCatching {
            val sessionId = player.audioSessionId
            if (sessionId != 0) {
                LoudnessEnhancer(sessionId).apply { enabled = false }
            } else null
        }.getOrNull()
    }

    DisposableEffect(player, enhancer) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                failed = true
            }
        }
        player.addListener(listener)
        onDispose {
            runCatching { enhancer?.release() }
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(player, muted, boostPercent, enhancer) {
        player.volume = if (muted) 0f else 1f
        runCatching {
            if (enhancer != null) {
                if (!muted && boostPercent > 0) {
                    enhancer.setTargetGain(boostPercent * 15)
                    enhancer.enabled = true
                } else {
                    enhancer.enabled = false
                }
            }
        }
    }

    LaunchedEffect(mutePulse) {
        if (mutePulse > 0) {
            showMuteOverlay = true
            delay(750)
            showMuteOverlay = false
        }
    }

    // Генерация превью-эскиза кадра при перемотке по таймлайну
    LaunchedEffect(scrubbing, scrubFraction, durationMs) {
        if (!scrubbing || durationMs <= 0L) {
            scrubPreview = null
            return@LaunchedEffect
        }
        delay(60)
        val bucketSec = ((scrubFraction * durationMs) / 1000L).toLong()
        val cacheKey = "$id#$bucketSec"
        val cached = scrubFrameCache.get(cacheKey)
        if (cached != null) {
            scrubPreview = cached
            return@LaunchedEffect
        }
        val frame = withContext(Dispatchers.IO) {
            extractScrubFrame(context, video.uri, bucketSec * 1_000_000L)
        }
        if (frame != null) {
            scrubFrameCache.put(cacheKey, frame)
            if (scrubbing) scrubPreview = frame
        }
    }

    LaunchedEffect(player, active) {
        if (!active) {
            holdingPause = false
            player.seekTo(0)
            return@LaunchedEffect
        }
        val resumingSame = store.lastUri == id
        store.lastUri = id
        if (!resumingSame) {
            store.lastPosition = 0L
        }
        var played = 0
        while (true) {
            delay(200)
            val length = player.duration
            if (length > 0) {
                durationMs = length
                if (!scrubbing) {
                    progress = (player.currentPosition.toFloat() / length).coerceIn(0f, 1f)
                }
            }
            if (player.isPlaying) {
                store.lastPosition = player.currentPosition
                played += 200
                if (played >= 1000) {
                    played = 0
                    store.addSecond(id)
                    onSecond()
                }
            }
        }
    }

    LaunchedEffect(player, active, holdingPause, visible, scrubbing) {
        player.playWhenReady = active && visible && !holdingPause && !scrubbing
    }

    LaunchedEffect(player, speed) {
        player.setPlaybackSpeed(speed)
    }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        onToggleMute()
                        mutePulse++
                    },
                    onLongPress = {
                        holdingPause = true
                    },
                    onPress = {
                        tryAwaitRelease()
                        holdingPause = false
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { ctx -> LayoutInflater.from(ctx).inflate(R.layout.player, null) as PlayerView },
            update = { it.player = player },
            onRelease = { it.player = null },
            modifier = Modifier.fillMaxSize()
        )

        // Кинематографический градиент снизу
        AnimatedVisibility(
            visible = !cleanScreen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.45f),
                                Color.Black.copy(alpha = 0.85f)
                            )
                        )
                    )
            )
        }

        // Свайпы по краям: слева яркость, справа громкость + Boost 200%
        EdgeSwipe(
            modifier = Modifier.align(Alignment.CenterStart),
            brightness = true,
            boostPercent = boostPercent,
            onBoostChange = onBoostChange,
            onHud = { hud = it }
        )
        EdgeSwipe(
            modifier = Modifier.align(Alignment.CenterEnd),
            brightness = false,
            boostPercent = boostPercent,
            onBoostChange = {
                if (muted && it > 0) onToggleMute()
                onBoostChange(it)
            },
            onHud = {
                if (it != null && muted) onToggleMute()
                hud = it
            }
        )

        // При удержании — тихая пауза без лишней иконки паузы
        if (failed) {
            Text(
                text = "Не удалось открыть видео",
                color = Color.White,
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            )
        }

        // Стеклянный HUD в стиле Lark Player
        AnimatedVisibility(
            visible = hud != null,
            enter = scaleIn(initialScale = 0.9f) + fadeIn(),
            exit = scaleOut(targetScale = 0.9f) + fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            hud?.let { state -> LarkHud(state) }
        }

        // Центральный импульс при тапе (Звук вкл/выкл)
        AnimatedVisibility(
            visible = showMuteOverlay && hud == null && !holdingPause,
            enter = scaleIn(initialScale = 0.75f) + fadeIn(),
            exit = scaleOut(targetScale = 0.85f) + fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.6f))
                    .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                    contentDescription = null,
                    tint = if (muted) Color(0xFFFF5A6E) else Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }
        }

        // Эскиз кадра и таймкод при перемотке по таймлайну
        AnimatedVisibility(
            visible = scrubbing && durationMs > 0,
            enter = scaleIn(initialScale = 0.92f) + fadeIn(),
            exit = scaleOut(targetScale = 0.92f) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 78.dp)
        ) {
            val targetMs = (scrubFraction * durationMs).toLong()
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xEB121216))
                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(20.dp))
                    .padding(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(126.dp)
                        .aspectRatio(9f / 16f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF1E1E26)),
                    contentAlignment = Alignment.Center
                ) {
                    scrubPreview?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Эскиз кадра",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = formatTime(targetMs),
                        color = Color(0xFFFF4D63),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = " / ${formatTime(durationMs)}",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Нижняя инфо-панель: название + статус звука + таймер
        AnimatedVisibility(
            visible = !cleanScreen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = video.name.substringBeforeLast('.'),
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (durationMs > 0) {
                        val curMs = if (scrubbing) (scrubFraction * durationMs).toLong() else (progress * durationMs).toLong()
                        Text(
                            text = "${formatTime(curMs)} / ${formatTime(durationMs)}" +
                                if (boostPercent > 0 && !muted) "  •  Усиление +$boostPercent%" else "",
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 12.sp,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }

                // Быстрая кнопка звука в углу
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .clickable { onToggleMute() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        contentDescription = "Звук",
                        tint = if (muted) Color(0xFFFF5A6E) else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Плавная интерактивная полоса прогресса в самом низу
        val shownProgress = if (scrubbing) scrubFraction else progress
        val barHeight by animateDpAsState(targetValue = if (scrubbing) 8.dp else 3.dp, label = "bar")
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(26.dp)
                .pointerInput(durationMs) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            if (durationMs > 0) {
                                scrubbing = true
                                scrubFraction = (offset.x / size.width).coerceIn(0f, 1f)
                            }
                        },
                        onDragEnd = {
                            if (scrubbing && durationMs > 0) {
                                val target = (scrubFraction * durationMs).toLong()
                                player.seekTo(target)
                                progress = scrubFraction
                                store.lastPosition = target
                            }
                            scrubbing = false
                        },
                        onDragCancel = {
                            scrubbing = false
                        }
                    ) { change, _ ->
                        change.consume()
                        if (durationMs > 0) {
                            scrubFraction = (change.position.x / size.width).coerceIn(0f, 1f)
                        }
                    }
                },
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(barHeight)
                    .background(Color.White.copy(alpha = 0.22f))
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(shownProgress)
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFFB80C21), Color(0xFFFF334B))
                            )
                        )
                )
            }
        }
    }
}

private fun extractScrubFrame(context: Context, uri: Uri, timeUs: Long): Bitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        retriever.getScaledFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST, 216, 384)
    } catch (_: Exception) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

/** Премиальный вертикальный HUD яркости и громкости (до 200%) в стиле Lark Player. */
@Composable
private fun LarkHud(state: HudState) {
    val percent = (state.level * 100).toInt()
    val boosted = !state.isBrightness && state.level > 1.01f
    val targetFill = if (state.isBrightness) {
        state.level.coerceIn(0f, 1f)
    } else {
        (state.level / 2f).coerceIn(0f, 1f)
    }
    val fillRatio by animateFloatAsState(targetValue = targetFill, label = "hud_fill")

    val icon = when {
        state.isBrightness -> Icons.Rounded.BrightnessHigh
        percent == 0 -> Icons.Rounded.VolumeOff
        else -> Icons.Rounded.VolumeUp
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(28.dp))
            .background(Color(0xCC121216))
            .border(
                width = 1.dp,
                color = if (boosted) Color(0xFFFF334B).copy(alpha = 0.6f) else Color.White.copy(alpha = 0.16f),
                shape = RoundedCornerShape(28.dp)
            )
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (boosted) Color(0xFFFF4D63) else Color.White,
            modifier = Modifier.size(24.dp)
        )
        Box(
            modifier = Modifier
                .width(12.dp)
                .height(140.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.16f)),
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(fillRatio)
                    .clip(CircleShape)
                    .background(
                        if (boosted) {
                            Brush.verticalGradient(listOf(Color(0xFFFF4D63), Color(0xFFB80C21)))
                        } else {
                            Brush.verticalGradient(listOf(Color.White, Color(0xFFD0D0D8)))
                        }
                    )
            )
        }
        Text(
            text = "$percent%",
            color = if (boosted) Color(0xFFFF5A6E) else Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/** Полоса у края экрана: слева яркость, справа громкость (0–200%). */
@Composable
private fun EdgeSwipe(
    modifier: Modifier,
    brightness: Boolean,
    boostPercent: Int,
    onBoostChange: (Int) -> Unit,
    onHud: (HudState?) -> Unit
) {
    val context = LocalContext.current
    Box(
        modifier
            .width(50.dp)
            .fillMaxHeight(0.68f)
            .pointerInput(brightness, boostPercent) {
                val window = (context as? Activity)?.window
                val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                var level = 0f
                detectVerticalDragGestures(
                    onDragStart = {
                        level = if (brightness) {
                            window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: 0.5f
                        } else {
                            val sys = audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
                            if (sys >= 0.99f && boostPercent > 0) {
                                1f + (boostPercent / 100f)
                            } else {
                                sys
                            }
                        }
                        onHud(HudState(brightness, level))
                    },
                    onDragEnd = { onHud(null) },
                    onDragCancel = { onHud(null) }
                ) { change, amount ->
                    change.consume()
                    if (brightness) {
                        level = (level - amount / size.height).coerceIn(0.01f, 1f)
                        window?.let {
                            val params = it.attributes
                            params.screenBrightness = level
                            it.attributes = params
                        }
                    } else {
                        level = (level - (amount / size.height) * 1.6f).coerceIn(0f, 2f)
                        if (level <= 1f) {
                            audio.setStreamVolume(AudioManager.STREAM_MUSIC, (level * max).toInt(), 0)
                            onBoostChange(0)
                        } else {
                            audio.setStreamVolume(AudioManager.STREAM_MUSIC, max, 0)
                            onBoostChange(((level - 1f) * 100).toInt().coerceIn(0, 100))
                        }
                    }
                    onHud(HudState(brightness, level))
                }
            }
    )
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val min = totalSec / 60
    val sec = totalSec % 60
    return "%d:%02d".format(min, sec)
}
