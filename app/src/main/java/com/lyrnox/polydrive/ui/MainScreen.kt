package com.lyrnox.polydrive.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lyrnox.polydrive.data.Api
import com.lyrnox.polydrive.data.FileItem
import com.lyrnox.polydrive.ui.theme.Blue
import com.lyrnox.polydrive.ui.theme.GradientBackground
import com.lyrnox.polydrive.ui.theme.Sub
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(api: Api, onUnauthorized: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    var preview by remember { mutableStateOf<FileItem?>(null) }
    val driveVm: DriveViewModel = viewModel(factory = remember(api) { DriveVMFactory(api) })
    val beVm: BackendsViewModel = viewModel(factory = remember(api) { BeVMFactory(api) })
    val tasksVm: TasksViewModel = viewModel(factory = remember(api) { TasksVMFactory(api) })

    val appCtx = LocalContext.current.applicationContext
    LaunchedEffect(api) {
        driveVm.onUnauthorized = onUnauthorized
        beVm.onUnauthorized = onUnauthorized
        tasksVm.onUnauthorized = onUnauthorized
        driveVm.attach(appCtx)
    }

    val previewFile = preview
    if (previewFile != null) {
        PreviewScreen(file = previewFile, vm = driveVm, onBack = { preview = null })
        return
    }

    GradientBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = { Text("polydrive", fontWeight = FontWeight.ExtraBold) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                )
            },
        ) { pad ->
            Column(Modifier.padding(pad)) {
                // 文件 / 存储后端 切换
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .padding(4.dp),
                ) {
                    SegButton("文件", tab == 0, Modifier.weight(1f)) { tab = 0 }
                    SegButton("存储后端", tab == 1, Modifier.weight(1f)) { tab = 1 }
                    SegButton("备份任务", tab == 2, Modifier.weight(1f)) { tab = 2 }
                }
                if (tab == 0) {
                    FilesPane(driveVm, onPreview = { preview = it })
                } else if (tab == 1) {
                    BackendsPane(beVm)
                } else {
                    TasksPane(tasksVm)
                }
            }
        }
    }
}

@Composable
private fun SegButton(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) Color.White else Color.Transparent,
            contentColor = if (selected) Blue else Sub,
        ),
        elevation = null,
    ) {
        Text(label, fontWeight = FontWeight.SemiBold)
    }
}
