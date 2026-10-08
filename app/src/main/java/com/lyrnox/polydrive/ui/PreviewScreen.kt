package com.lyrnox.polydrive.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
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
    var url by remember(file.id) { mutableStateOf<String?>(null) }
    var err by remember(file.id) { mutableStateOf<String?>(null) }
    val kind = mimeKindOf(file.name, file.mime)

    LaunchedEffect(file.id) {
        try {
            url = vm.linkFor(file) // 直链已持久化缓存，二次打开免请求
        } catch (e: Exception) {
            err = e.message
        }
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
                val u = url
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
                    kind == MimeKind.VIDEO -> VideoPlayer(u)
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
        ExoPlayer.Builder(ctx).build().apply {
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
private fun VideoPlayer(url: String) {
    val ctx = LocalContext.current
    val player = rememberPlayer(ctx, url)
    AndroidView(
        factory = { c ->
            PlayerView(c).apply {
                this.player = player
                useController = true
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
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
