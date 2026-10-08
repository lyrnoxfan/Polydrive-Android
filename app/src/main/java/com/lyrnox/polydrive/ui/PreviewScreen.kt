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
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.lyrnox.polydrive.data.FileItem
import com.lyrnox.polydrive.ui.theme.Blue
import com.lyrnox.polydrive.ui.theme.GradientBackground
import com.lyrnox.polydrive.ui.theme.Sub
import com.lyrnox.polydrive.util.MimeKind
import com.lyrnox.polydrive.util.mimeKindOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreviewScreen(file: FileItem, vm: DriveViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var url by remember(file.id) { mutableStateOf<String?>(null) }
    var err by remember(file.id) { mutableStateOf<String?>(null) }
    val kind = mimeKindOf(file.name, file.mime)

    LaunchedEffect(file.id) {
        try {
            url = vm.linkFor(file)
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
                modifier = Modifier.padding(pad).fillMaxSize().padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                val u = url
                when {
                    err != null -> Text("预览失败: $err", color = Color(0xFFDC2626))
                    u == null -> CircularProgressIndicator(color = Blue)
                    kind == MimeKind.IMAGE -> AsyncImage(
                        model = u,
                        contentDescription = file.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                    )
                    kind == MimeKind.VIDEO -> VideoPlayer(u)
                    kind == MimeKind.AUDIO -> AudioPlayer(u)
                    else -> Text("该格式不支持预览", color = Sub)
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

@Composable
private fun AudioPlayer(url: String) {
    val ctx = LocalContext.current
    val player = rememberPlayer(ctx, url)
    var playing by remember { mutableStateOf(true) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("🎵", fontSize = 64.sp)
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = {
                    if (player.isPlaying) player.pause() else player.play()
                    playing = player.isPlaying
                },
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
        Spacer(Modifier.height(8.dp))
        Text("正在播放", color = Sub)
    }
}
