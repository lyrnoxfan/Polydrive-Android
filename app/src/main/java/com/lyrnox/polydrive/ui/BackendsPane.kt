package com.lyrnox.polydrive.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lyrnox.polydrive.data.Api
import com.lyrnox.polydrive.data.Backend
import com.lyrnox.polydrive.data.UnauthorizedException
import com.lyrnox.polydrive.ui.theme.Blue
import com.lyrnox.polydrive.ui.theme.GlassCard
import com.lyrnox.polydrive.ui.theme.Sub
import com.lyrnox.polydrive.util.fmtTime
import kotlinx.coroutines.launch

class BackendsViewModel(val api: Api) : ViewModel() {
    var onUnauthorized: () -> Unit = {}
    var backends by mutableStateOf(emptyList<Backend>())
    var loading by mutableStateOf(false)
    var notice by mutableStateOf<String?>(null)

    fun refresh() {
        viewModelScope.launch {
            loading = true
            try {
                backends = api.backends()
            } catch (e: UnauthorizedException) {
                onUnauthorized()
            } catch (e: Exception) {
                notice = "加载失败: ${e.message}"
            } finally {
                loading = false
            }
        }
    }

    fun check(b: Backend) {
        viewModelScope.launch {
            try {
                val ok = api.checkBackend(b.id)
                notice = if (ok) "连接正常" else "连接失败"
                refresh()
            } catch (e: UnauthorizedException) {
                onUnauthorized()
            } catch (e: Exception) {
                notice = "检查失败: ${e.message}"
            }
        }
    }

    fun toggle(b: Backend) {
        viewModelScope.launch {
            try {
                api.setBackendEnabled(b.id, !b.enabled)
                refresh()
            } catch (e: UnauthorizedException) {
                onUnauthorized()
            } catch (e: Exception) {
                notice = "失败: ${e.message}"
            }
        }
    }

    fun delete(b: Backend) {
        viewModelScope.launch {
            try {
                api.deleteBackend(b.id)
                notice = "已删除"
                refresh()
            } catch (e: UnauthorizedException) {
                onUnauthorized()
            } catch (e: Exception) {
                notice = "失败: ${e.message}"
            }
        }
    }

    fun addTelegram(name: String, token: String, chatId: String, prio: Int) {
        viewModelScope.launch {
            try {
                val id = api.addTelegramBackend(name, token, chatId, prio)
                val ok = try {
                    api.checkBackend(id)
                } catch (_: Exception) {
                    false
                }
                notice = if (ok) "添加成功，连接正常 ✅（已有文件会自动补备份）"
                else "已添加，但连接检查失败，请检查配置 ⚠️"
                refresh()
            } catch (e: UnauthorizedException) {
                onUnauthorized()
            } catch (e: Exception) {
                notice = "添加失败: ${e.message}"
            }
        }
    }

    fun addWebdav(name: String, url: String, user: String, pass: String, prio: Int) {
        viewModelScope.launch {
            try {
                val id = api.addWebdavBackend(name, url, user, pass, prio)
                val ok = try {
                    api.checkBackend(id)
                } catch (_: Exception) {
                    false
                }
                notice = if (ok) "添加成功，连接正常 ✅（已有文件会自动补备份）"
                else "已添加，但连接检查失败，请检查配置 ⚠️"
                refresh()
            } catch (e: UnauthorizedException) {
                onUnauthorized()
            } catch (e: Exception) {
                notice = "添加失败: ${e.message}"
            }
        }
    }
}

class BeVMFactory(private val api: Api) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = BackendsViewModel(api) as T
}

@Composable
fun BackendsPane(vm: BackendsViewModel) {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.refresh() }
    LaunchedEffect(vm.notice) {
        vm.notice?.let { snackbar.showSnackbar(it); vm.notice = null }
    }
    var showAdd by remember { mutableStateOf(false) }
    var delTarget by remember { mutableStateOf<Backend?>(null) }

    Box(Modifier.fillMaxSize()) {
        if (vm.loading && vm.backends.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Blue)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                if (vm.backends.isEmpty()) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                            Text("还没有存储后端，先加个 Telegram 机器人", color = Sub, fontSize = 14.sp)
                        }
                    }
                }
                items(vm.backends, key = { it.id }) { b ->
                    BackendCard(b, vm, onDelete = { delTarget = b })
                }
                item {
                    Row(
                        Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { showAdd = true },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Blue.copy(alpha = 0.12f), contentColor = Blue),
                        ) { Text("+ 添加存储后端") }
                    }
                    Spacer(Modifier.height(90.dp))
                }
            }
        }
        SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp))
    }

    if (showAdd) {
        AddBackendDialog(onDismiss = { showAdd = false }, vm = vm)
    }

    delTarget?.let { b ->
        AlertDialog(
            onDismissRequest = { delTarget = null },
            title = { Text("删除后端") },
            text = { Text("删除「${b.name}」？其上的分片记录会清除，文件可能丢失副本。") },
            confirmButton = {
                TextButton(onClick = { delTarget = null; vm.delete(b) }) {
                    Text("删除", color = Color(0xFFDC2626))
                }
            },
            dismissButton = { TextButton(onClick = { delTarget = null }) { Text("取消") } },
        )
    }
}

@Composable
private fun BackendCard(b: Backend, vm: BackendsViewModel, onDelete: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 5.dp)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(10.dp).clip(CircleShape)
                        .background(if (b.healthy) Color(0xFF22C55E) else Color(0xFFEF4444)),
                )
                Spacer(Modifier.width(10.dp))
                Text(b.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                Text(
                    if (b.type == "telegram") "🤖 Telegram" else "💾 WebDAV",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Blue,
                    modifier = Modifier.clip(RoundedCornerShape(20.dp))
                        .background(Blue.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "优先级 ${b.priority} · ${if (b.enabled) "已启用" else "已停用"}" +
                    (b.lastCheck?.let { " · 检查于 ${fmtTime(it)}" } ?: ""),
                color = Sub,
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { vm.check(b) }) { Text("检查", color = Blue) }
                TextButton(onClick = { vm.toggle(b) }) {
                    Text(if (b.enabled) "停用" else "启用", color = Blue)
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDelete) { Text("删除", color = Color(0xFFDC2626)) }
            }
        }
    }
}

@Composable
private fun AddBackendDialog(onDismiss: () -> Unit, vm: BackendsViewModel) {
    var isTg by remember { mutableStateOf(true) }
    var name by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var chatId by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var prio by remember { mutableStateOf(if (isTg) "5" else "1") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isTg) "添加 Telegram 机器人" else "添加 WebDAV 备库") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { isTg = true; prio = "5" }) {
                        Text("Telegram", color = if (isTg) Blue else Sub, fontWeight = if (isTg) FontWeight.Bold else FontWeight.Normal)
                    }
                    TextButton(onClick = { isTg = false; prio = "1" }) {
                        Text("WebDAV", color = if (!isTg) Blue else Sub, fontWeight = if (!isTg) FontWeight.Bold else FontWeight.Normal)
                    }
                }
                OutlinedTextField(name, { name = it }, label = { Text("名称") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (isTg) {
                    OutlinedTextField(token, { token = it }, label = { Text("Bot Token") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(chatId, { chatId = it }, label = { Text("频道 ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                } else {
                    OutlinedTextField(url, { url = it }, label = { Text("WebDAV 地址") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(user, { user = it }, label = { Text("用户名") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(pass, { pass = it }, label = { Text("密码") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                }
                OutlinedTextField(
                    prio, { prio = it }, label = { Text("优先级（越大越优先）") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isBlank()) {
                    vm.notice = "请填写名称"
                    return@TextButton
                }
                val p = prio.toIntOrNull() ?: 0
                if (isTg) vm.addTelegram(name.trim(), token.trim(), chatId.trim(), p)
                else vm.addWebdav(name.trim(), url.trim(), user.trim(), pass, p)
                onDismiss()
            }) { Text("添加") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
