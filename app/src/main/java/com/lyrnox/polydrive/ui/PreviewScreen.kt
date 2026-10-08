package com.lyrnox.polydrive.ui

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.lyrnox.polydrive.data.FileItem
import com.lyrnox.polydrive.ui.theme.Blue
import com.lyrnox.polydrive.ui.theme.GlassCard
import com.lyrnox.polydrive.ui.theme.GradientBackground
import com.lyrnox.polydrive.ui.theme.Sub
import com.lyrnox.polydrive.util.MimeKind
import com.lyrnox.polydrive.util.mimeKindOf
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreviewScreen(file: FileItem, vm: DriveViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val activity = ctx as? Activity
    var url by remember(file.id) { mutableStateOf<String?>(null) }
    var err by remember(file.id) { mutableStateOf<String?>(null) }
    var fullscreen by remember { mutableStateOf(false) }
    val kind = mimeKindOf(file.name, file.mime)

    LaunchedEffect(file.id) {
        try {
            url = vm.linkFor(file) // 直链已持久化缓存，二次打开免请求
        } catch (e: Exception) {
            err = e.message
        }
    }

    fun setFullscreen(v: Boolean) {
        fullscreen = v
        activity?.requestedOrientation = if (v) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    val u = url
    // 播放器上提到预览页：全屏/退出全屏不重建播放器，播放不中断、不重新缓冲
    val videoPlayer: ExoPlayer? = if (u != null && kind == MimeKind.VIDEO) {
        rememberPlayer(ctx, u)
    } else null

    // 全屏播放：覆盖整个屏幕，强制横屏，返回键先退出全屏
    val vp = videoPlayer
    if (fullscreen && vp != null) {
        BackHandler { setFullscreen(false) }
        DisposableEffect(Unit) {
            onDispose {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            VideoPlayer(vp, fullscreen = true, onToggleFullscreen = { setFullscreen(false) })
        }
        return
    }

    GradientBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = { Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                        }
                    },
                    actions = {
                        TextButton(onClick = { vm.copyLink(ctx, file) }) { Text("复制直链", color = Blue) }
                        TextButton(onClick = { vm.download(ctx, file) }) { Text("下载", color = Blue) }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                )
            },
        ) { pad ->
            Box(
                modifier = Modifier.padding(pad).fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    err != null -> Text(
                        "预览失败: $err",
                        color = Color(0xFFDC2626),
                        modifier = Modifier.padding(24.dp),
                    )
                    u == null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = Blue)
                        Spacer(Modifier.height(12.dp))
                        Text("正在获取预览链接…", color = Sub, fontSize = 13.sp)
                    }
                    kind == MimeKind.IMAGE -> AsyncImage(
                        model = u,
                        contentDescription = file.name,
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        contentScale = ContentScale.Fit,
                    )
                    kind == MimeKind.VIDEO -> {
                        val p = videoPlayer
                        if (p != null) {
                            VideoPlayer(
                                p,
                                fullscreen = false,
                                onToggleFullscreen = { setFullscreen(true) },
                            )
                        } else {
                            CircularProgressIndicator(color = Blue)
                        }
                    }
                    kind == MimeKind.AUDIO -> AudioPlayer(u, file.name)
                    else -> Text("该格式不支持预览", color = Sub)
                }

                // 预览页内下载时的传输进度
                vm.transfer?.let { t ->
                    GlassCard(
                        Modifier.align(Alignment.BottomCenter)
                            .padding(horizontal = 20.dp).padding(bottom = 24.dp),
                    ) {
                        Column(Modifier.padding(16.dp, 12.dp)) {
                            Text(
                                t.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 13.sp,
                            )
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { t.progress.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(t.status, color = Sub, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberPlayer(ctx: Context, url: String): ExoPlayer {
    val player = remember(url) {
        // 启播更快：首屏缓冲降到 1 秒
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 30_000, 1_000, 2_000)
            .build()
        ExoPlayer.Builder(ctx).setLoadControl(loadControl).build().apply {
            setMediaItem(MediaItem.fromUri(url))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(url) {
        onDispose { player.release() }
    }
    return player
}

@Composable
private fun VideoPlayer(player: ExoPlayer, fullscreen: Boolean, onToggleFullscreen: () -> Unit) {
    var playing by remember { mutableStateOf(false) }
    var buffering by remember { mutableStateOf(true) }
    var duration by remember { mutableLongStateOf(0L) }
    var position by remember { mutableLongStateOf(0L) }
    var buffered by remember { mutableLongStateOf(0L) }
    var showControls by remember { mutableStateOf(true) }
    var seeking by remember { mutableStateOf(false) }
    var seekPos by remember { mutableLongStateOf(0L) }
    var errMsg by remember { mutableStateOf<String?>(null) }

    DisposableEffect(player) {
        // 全屏切换导致 UI 重建时，从播放器同步一份当前状态
        playing = player.isPlaying
        buffering = player.playbackState == Player.STATE_BUFFERING
        duration = player.duration.coerceAtLeast(0L)
        position = player.currentPosition
        buffered = player.bufferedPosition
        errMsg = player.playerError?.message
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                buffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) {
                    duration = player.duration.coerceAtLeast(0L)
                    buffering = false
                }
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }
            override fun onPlayerError(e: PlaybackException) {
                errMsg = e.message
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(playing, seeking) {
        while (playing && !seeking) {
            position = player.currentPosition
            buffered = player.bufferedPosition
            delay(500)
        }
    }

    // 播放中 3 秒无操作自动隐藏控制条
    LaunchedEffect(showControls, playing) {
        if (showControls && playing) {
            delay(3000)
            showControls = false
        }
    }

    Box(
        modifier = (if (fullscreen) Modifier.fillMaxSize()
        else Modifier.fillMaxWidth().aspectRatio(16f / 9f))
            .clip(RoundedCornerShape(if (fullscreen) 0.dp else 20.dp))
            .background(Color(0xFF0F1E33))
            .clickable { if (errMsg == null) showControls = !showControls },
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            factory = { c ->
                PlayerView(c).apply {
                    this.player = player
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (buffering && errMsg == null) {
            CircularProgressIndicator(color = Color.White)
        }

        // 暂停时中央大播放键
        if (!playing && !buffering && errMsg == null && showControls) {
            IconButton(
                onClick = { player.play() },
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.92f)),
            ) {
                Icon(Icons.Filled.PlayArrow, "播放", tint = Blue, modifier = Modifier.size(40.dp))
            }
        }

        errMsg?.let { msg ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(16.dp),
            ) {
                Text("播放失败", color = Color.White, fontWeight = FontWeight.Bold)
                if (!msg.isNullOrBlank()) {
                    Text(
                        msg,
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Button(onClick = {
                    errMsg = null
                    player.seekTo(0)
                    player.prepare()
                    player.play()
                }) { Text("重试") }
            }
        }

        // 底部控制条
        if (showControls && errMsg == null) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f)),
                        ),
                    )
                    .padding(horizontal = 12.dp)
                    .padding(top = 24.dp, bottom = 8.dp),
            ) {
                val shownPos = if (seeking) seekPos else position
                val durF = duration.toFloat().coerceAtLeast(1f)
                Box(
                    modifier = Modifier.fillMaxWidth().height(28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    // 缓冲进度底条
                    LinearProgressIndicator(
                        progress = {
                            (buffered.toFloat() / durF).coerceIn(0f, 1f)
                        },
                        modifier = Modifier.fillMaxWidth().height(4.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = Color.White.copy(alpha = 0.35f),
                        trackColor = Color.Transparent,
                    )
                    Slider(
                        value = shownPos.toFloat().coerceIn(0f, durF),
                        onValueChange = { seeking = true; seekPos = it.toLong() },
                        onValueChangeFinished = {
                            player.seekTo(seekPos)
                            position = seekPos
                            seeking = false
                        },
                        valueRange = 0f..durF,
                        enabled = duration > 0,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Blue,
                            inactiveTrackColor = Color.Transparent,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(fmtMs(shownPos), color = Color.White, fontSize = 12.sp)
                    Text(" / ", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                    Text(fmtMs(duration), color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                    Spacer(Modifier.weight(1f))
                    IconButton(
                        onClick = { player.seekTo((player.currentPosition - 10_000).coerceAtLeast(0)) },
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(Icons.Filled.Replay10, "后退10秒", tint = Color.White)
                    }
                    IconButton(
                        onClick = { if (player.isPlaying) player.pause() else player.play() },
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            if (playing) "暂停" else "播放",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                    IconButton(
                        onClick = { player.seekTo(player.currentPosition + 10_000) },
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(Icons.Filled.Forward10, "前进10秒", tint = Color.White)
                    }
                    IconButton(
                        onClick = onToggleFullscreen,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            if (fullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                            if (fullscreen) "退出全屏" else "全屏",
                            tint = Color.White,
                        )
                    }
                }
            }
        }
    }
}

private fun fmtMs(ms: Long): String {
    if (ms < 0) return "0:00"
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

@Composable
private fun AudioPlayer(url: String, fileName: String) {
    val ctx = LocalContext.current
    val player = rememberPlayer(ctx, url)
    var playing by remember { mutableStateOf(false) }
    var buffering by remember { mutableStateOf(true) }
    var duration by remember { mutableLongStateOf(0L) }
    var position by remember { mutableLongStateOf(0L) }
    var seeking by remember { mutableStateOf(false) }
    var seekPos by remember { mutableLongStateOf(0L) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                buffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) {
                    duration = player.duration.coerceAtLeast(0L)
                    buffering = false
                }
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(playing, seeking) {
        while (playing && !seeking) {
            position = player.currentPosition
            delay(500)
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(24.dp),
    ) {
        Text("🎵", fontSize = 64.sp)
        Spacer(Modifier.height(8.dp))
        Text(
            fileName,
            fontSize = 15.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(16.dp))

        val shownPos = if (seeking) seekPos else position
        Slider(
            value = shownPos.toFloat().coerceIn(0f, duration.toFloat().coerceAtLeast(1f)),
            onValueChange = { seeking = true; seekPos = it.toLong() },
            onValueChangeFinished = {
                player.seekTo(seekPos)
                position = seekPos
                seeking = false
            },
            valueRange = 0f..duration.toFloat().coerceAtLeast(1f),
            enabled = duration > 0,
            colors = SliderDefaults.colors(thumbColor = Blue, activeTrackColor = Blue),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.fillMaxWidth()) {
            Text(fmtMs(shownPos), color = Sub, fontSize = 12.sp)
            Spacer(Modifier.weight(1f))
            Text(fmtMs(duration), color = Sub, fontSize = 12.sp)
        }
        Spacer(Modifier.height(8.dp))

        if (buffering) {
            CircularProgressIndicator(color = Blue, modifier = Modifier.size(48.dp))
        } else {
            IconButton(
                onClick = { if (player.isPlaying) player.pause() else player.play() },
                modifier = Modifier.size(64.dp),
            ) {
                Icon(
                    if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    if (playing) "暂停" else "播放",
                    tint = Blue,
                    modifier = Modifier.size(48.dp),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            when {
                buffering -> "缓冲中…"
                playing -> "正在播放"
                else -> "已暂停"
            },
            color = Sub,
            fontSize = 13.sp,
        )
    }
}
