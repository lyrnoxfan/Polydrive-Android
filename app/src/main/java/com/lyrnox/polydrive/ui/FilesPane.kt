package com.lyrnox.polydrive.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.lyrnox.polydrive.data.FileItem
import com.lyrnox.polydrive.ui.theme.Blue
import com.lyrnox.polydrive.ui.theme.GlassCard
import com.lyrnox.polydrive.ui.theme.Ink
import com.lyrnox.polydrive.ui.theme.Sub
import com.lyrnox.polydrive.util.MimeKind
import com.lyrnox.polydrive.util.fmtSize
import com.lyrnox.polydrive.util.fmtTime
import com.lyrnox.polydrive.util.folderIcon
import com.lyrnox.polydrive.util.iconFor
import com.lyrnox.polydrive.util.mimeKindOf

data class InputDialog(val title: String, val initial: String, val onConfirm: (String) -> Unit)
data class Confirm(val title: String, val message: String, val onConfirm: () -> Unit)

private val sortLabels = linkedMapOf(
    "time_desc" to "时间 ↓",
    "time_asc" to "时间 ↑",
    "name_asc" to "名称 A-Z",
    "name_desc" to "名称 Z-A",
    "size_desc" to "大小 ↓",
    "size_asc" to "大小 ↑",
)

@Composable
fun FilesPane(vm: DriveViewModel, onPreview: (FileItem) -> Unit) {
    val ctx = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.refresh() }
    LaunchedEffect(vm.notice) {
        vm.notice?.let { snackbar.showSnackbar(it); vm.notice = null }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.upload(ctx, uri)
    }
    var inputDialog by remember { mutableStateOf<InputDialog?>(null) }
    var confirm by remember { mutableStateOf<Confirm?>(null) }
    var actionFile by remember { mutableStateOf<FileItem?>(null) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Breadcrumb(vm)
            Toolbar(
                vm,
                onNewFolder = {
                    inputDialog = InputDialog("新建文件夹", "") {
                        if (!it.contains("/")) vm.newFolder(it) else vm.notice = "名称不能含 /"
                    }
                },
                onBackupAll = {
                    confirm = Confirm("备份全部", "把全部文件备份到所有仓库？") { vm.backupAll() }
                },
            )
            if (vm.loading && vm.files.isEmpty() && vm.folders.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Blue)
                }
            } else if (vm.files.isEmpty() && vm.folders.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("空文件夹，点右下角 + 上传，或新建子文件夹", color = Sub, fontSize = 14.sp)
                }
            } else if (vm.grid) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(vm.folders) { name ->
                        FolderCard(name, onOpen = { vm.navTo(childPath(vm.path, name)) }, onRename = {
                            inputDialog = InputDialog("重命名文件夹", name) {
                                if (!it.contains("/")) vm.renameFolder(name, it) else vm.notice = "名称不能含 /"
                            }
                        })
                    }
                    items(vm.sortedFiles, key = { it.id }) { f ->
                        FileCard(f, vm, onOpen = { actionFile = f })
                    }
                }
                Spacer(Modifier.height(90.dp))
            } else {
                LazyColumn {
                    items(vm.folders) { name ->
                        FolderRow(
                            name,
                            onOpen = { vm.navTo(childPath(vm.path, name)) },
                            onRename = {
                                inputDialog = InputDialog("重命名文件夹", name) {
                                    if (!it.contains("/")) vm.renameFolder(name, it) else vm.notice = "名称不能含 /"
                                }
                            },
                        )
                    }
                    items(vm.sortedFiles, key = { it.id }) { f ->
                        FileRow(f, vm, onMenu = { actionFile = f }, onPreview = onPreview)
                    }
                    item { Spacer(Modifier.height(90.dp)) }
                }
            }
        }
        if (!vm.selectionMode) {
            FloatingActionButton(
                onClick = { picker.launch(arrayOf("*/*")) },
                modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
                containerColor = Blue,
            ) {
                Icon(Icons.Filled.Add, "上传", tint = Color.White)
            }
        } else {
            // 多选模式底部操作条
            GlassCard(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp)
                    .padding(horizontal = 16.dp),
            ) {
                Row(
                    Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { vm.selectAll() }) {
                        Text("全选", color = Blue, fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(
                        onClick = { vm.downloadSelected(ctx) },
                        enabled = vm.selection.isNotEmpty(),
                    ) {
                        Text(
                            "⬇️ 下载选中(${vm.selection.size})",
                            color = Blue,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    TextButton(onClick = { vm.clearSelection() }) {
                        Text("取消", color = Sub)
                    }
                }
            }
        }
        SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 90.dp))
    }

    vm.transfer?.let { t ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text(t.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column {
                    LinearProgressIndicator(
                        progress = { t.progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(t.status, color = Sub, fontSize = 13.sp)
                }
            },
            confirmButton = {},
        )
    }

    actionFile?.let { f ->
        FileActionsDialog(
            f = f,
            vm = vm,
            ctx = ctx,
            onDismiss = { actionFile = null },
            onPreview = onPreview,
            askInput = { inputDialog = it },
            askConfirm = { confirm = it },
        )
    }

    inputDialog?.let { d ->
        var text by remember(d) { mutableStateOf(d.initial) }
        AlertDialog(
            onDismissRequest = { inputDialog = null },
            title = { Text(d.title) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val v = text.trim()
                    if (v.isNotEmpty()) {
                        inputDialog = null
                        d.onConfirm(v)
                    }
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { inputDialog = null }) { Text("取消") } },
        )
    }

    confirm?.let { c ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(c.title) },
            text = { Text(c.message) },
            confirmButton = {
                TextButton(onClick = { confirm = null; c.onConfirm() }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("取消") } },
        )
    }
}

private fun childPath(parent: String, name: String) =
    (if (parent == "/") "" else parent) + "/" + name

@Composable
private fun Breadcrumb(vm: DriveViewModel) {
    val segs = vm.path.split("/").filter { it.isNotEmpty() }
    LazyRow(
        modifier = Modifier.padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item {
            TextButton(onClick = { vm.navTo("/") }) { Text("🏠 根目录") }
        }
        var acc = ""
        segs.forEachIndexed { i, s ->
            acc += "/$s"
            val p = acc
            item { Text("/", color = Sub) }
            item {
                if (i == segs.lastIndex) Text(s, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp))
                else TextButton(onClick = { vm.navTo(p) }) { Text(s) }
            }
        }
    }
}

@Composable
private fun Toolbar(vm: DriveViewModel, onNewFolder: () -> Unit, onBackupAll: () -> Unit) {
    var sortOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onNewFolder) { Text("📁 新建文件夹", color = Blue, fontWeight = FontWeight.SemiBold) }
        TextButton(onClick = onBackupAll) { Text("☁️ 备份全部", color = Blue, fontWeight = FontWeight.SemiBold) }
        TextButton(onClick = { vm.toggleSelectionMode() }) {
            Text(
                if (vm.selectionMode) "✖ 退出多选" else "☑️ 多选",
                color = Blue,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.weight(1f))
        Box {
            TextButton(onClick = { sortOpen = true }) {
                Text(sortLabels[vm.sortKey] ?: "", color = Sub, fontSize = 13.sp)
            }
            DropdownMenu(expanded = sortOpen, onDismissRequest = { sortOpen = false }) {
                sortLabels.forEach { (k, label) ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = { vm.sortKey = k; sortOpen = false },
                    )
                }
            }
        }
        IconButton(onClick = { vm.grid = !vm.grid }) {
            Icon(if (vm.grid) Icons.Filled.ViewList else Icons.Filled.GridView, "切换视图", tint = Sub)
        }
        IconButton(onClick = { vm.refresh() }) {
            Icon(Icons.Filled.Refresh, "刷新", tint = Sub)
        }
    }
}

@Composable
private fun FolderRow(name: String, onOpen: () -> Unit, onRename: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)) {
        Row(
            modifier = Modifier.clickable(onClick = onOpen).padding(14.dp, 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(folderIcon, "文件夹", tint = Blue, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(12.dp))
            Text(name, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
            IconButton(onClick = onRename) {
                Icon(Icons.Filled.Edit, "重命名文件夹", tint = Sub, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun FolderCard(name: String, onOpen: () -> Unit, onRename: () -> Unit) {
    GlassCard(Modifier.clickable(onClick = onOpen)) {
        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(folderIcon, "文件夹", tint = Blue, modifier = Modifier.size(44.dp).padding(4.dp))
            Text(name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            TextButton(onClick = onRename) { Text("✏️", fontSize = 12.sp) }
        }
    }
}

@Composable
private fun ReplicaBadges(f: FileItem) {
    val maxPrio = f.replicas.maxOfOrNull { it.priority } ?: 0
    Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        f.replicas.forEach { r ->
            val ok = r.complete
            val star = if (r.priority == maxPrio && f.replicas.size > 1) "⭐" else ""
            val icon = if (r.type == "telegram") "🤖" else "💾"
            val label = if (ok) "$star$icon ${r.name}" else "$star$icon ${r.name} ${r.done}/${r.total}"
            Text(
                label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (ok) Blue else Color(0xFFB45309),
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (ok) Blue.copy(alpha = 0.12f) else Color(0xFFF59E0B).copy(alpha = 0.15f))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun ThumbBox(f: FileItem, vm: DriveViewModel, size: androidx.compose.ui.unit.Dp) {
    var url by remember(f.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(f.id) {
        try {
            url = vm.linkFor(f)
        } catch (_: Exception) {
        }
    }
    Box(
        modifier = Modifier.size(size).clip(RoundedCornerShape(14.dp))
            .background(Blue.copy(alpha = 0.1f)),
        contentAlignment = Alignment.Center,
    ) {
        val u = url
        if (u != null) {
            AsyncImage(
                model = u,
                contentDescription = f.name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(iconFor(f.name, f.mime), f.name, tint = Blue, modifier = Modifier.size(size * 0.55f))
        }
    }
}

@Composable
private fun FileRow(f: FileItem, vm: DriveViewModel, onMenu: () -> Unit, onPreview: (FileItem) -> Unit) {
    val kind = mimeKindOf(f.name, f.mime)
    val sel = vm.selectionMode
    GlassCard(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 5.dp)) {
        Row(
            Modifier.clickable {
                if (sel) vm.toggleSelect(f.id)
                else if (kind == MimeKind.IMAGE || kind == MimeKind.VIDEO || kind == MimeKind.AUDIO) onPreview(f)
                else onMenu()
            }.padding(14.dp, 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (sel) {
                Checkbox(
                    checked = vm.selection.contains(f.id),
                    onCheckedChange = { vm.toggleSelect(f.id) },
                    colors = CheckboxDefaults.colors(checkedColor = Blue),
                )
                Spacer(Modifier.width(4.dp))
            }
            if (kind == MimeKind.IMAGE && f.singleChunkEverywhere) {
                ThumbBox(f, vm, 44.dp)
            } else {
                Box(
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                        .background(Blue.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(iconFor(f.name, f.mime), f.name, tint = Blue, modifier = Modifier.size(24.dp))
                }
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    f.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text("${fmtSize(f.size)} · ${fmtTime(f.createdAt)}", color = Sub, fontSize = 12.sp)
                ReplicaBadges(f)
            }
            if (!sel) {
                IconButton(onClick = onMenu) {
                    Icon(Icons.Filled.MoreVert, "操作", tint = Sub)
                }
            }
        }
    }
}

@Composable
private fun FileCard(f: FileItem, vm: DriveViewModel, onOpen: () -> Unit) {
    val kind = mimeKindOf(f.name, f.mime)
    val sel = vm.selectionMode
    GlassCard(Modifier.clickable(onClick = { if (sel) vm.toggleSelect(f.id) else onOpen() })) {
        Box {
            Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (kind == MimeKind.IMAGE && f.singleChunkEverywhere) {
                ThumbBox(f, vm, 72.dp)
            } else {
                Box(
                    modifier = Modifier.size(72.dp).clip(RoundedCornerShape(14.dp))
                        .background(Blue.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(iconFor(f.name, f.mime), f.name, tint = Blue, modifier = Modifier.size(36.dp))
                }
            }
                Spacer(Modifier.height(6.dp))
                Text(f.name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(fmtSize(f.size), fontSize = 10.sp, color = Sub)
            }
            if (sel) {
                Checkbox(
                    checked = vm.selection.contains(f.id),
                    onCheckedChange = { vm.toggleSelect(f.id) },
                    colors = CheckboxDefaults.colors(checkedColor = Blue),
                    modifier = Modifier.align(Alignment.TopStart).padding(2.dp),
                )
            }
        }
    }
}

@Composable
private fun FileActionsDialog(
    f: FileItem,
    vm: DriveViewModel,
    ctx: Context,
    onDismiss: () -> Unit,
    onPreview: (FileItem) -> Unit,
    askInput: (InputDialog) -> Unit,
    askConfirm: (Confirm) -> Unit,
) {
    val kind = mimeKindOf(f.name, f.mime)
    val canPrev = kind == MimeKind.IMAGE || kind == MimeKind.VIDEO || kind == MimeKind.AUDIO
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(f.name, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 17.sp) },
        text = {
            Column {
                if (canPrev) ActionRow("👁️ 在线预览") { onDismiss(); onPreview(f) }
                ActionRow("⬇️ 下载") { onDismiss(); vm.download(ctx, f) }
                ActionRow("🔗 复制直链") { onDismiss(); vm.copyLink(ctx, f) }
                ActionRow("☁️ 备份到所有仓库") { onDismiss(); vm.backupOne(f) }
                ActionRow("✏️ 重命名") {
                    onDismiss()
                    askInput(InputDialog("重命名", f.name) { vm.renameFile(f, it) })
                }
                ActionRow("🗑️ 删除", danger = true) {
                    onDismiss()
                    askConfirm(Confirm("删除", "删除「${f.name}」？各存储后端上的分片也会一起删。") { vm.deleteFile(f) })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
private fun ActionRow(label: String, danger: Boolean = false, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(
            label,
            fontSize = 16.sp,
            color = if (danger) Color(0xFFDC2626) else Ink,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
