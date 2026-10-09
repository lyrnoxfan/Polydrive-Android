package com.lyrnox.polydrive.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lyrnox.polydrive.data.Api
import com.lyrnox.polydrive.data.UnauthorizedException
import com.lyrnox.polydrive.ui.theme.Blue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

class TasksViewModel(val api: Api) : ViewModel() {
    var tasks by mutableStateOf<List<Api.BackupTask>>(emptyList())
    var notice by mutableStateOf<String?>(null)
    var onUnauthorized: () -> Unit = {}

    fun load() {
        viewModelScope.launch {
            try {
                tasks = api.backupTasks()
            } catch (e: UnauthorizedException) {
                onUnauthorized()
            } catch (e: Exception) {
                notice = "加载失败: ${e.message}"
            }
        }
    }

    fun cancel(sha256: String) {
        viewModelScope.launch {
            try {
                api.backupCancel(sha256)
                notice = "已取消"
                load()
            } catch (e: UnauthorizedException) {
                onUnauthorized()
            } catch (e: Exception) {
                notice = "失败: ${e.message}"
            }
        }
    }

    fun clearDone() {
        viewModelScope.launch {
            try {
                api.backupClearDone()
                notice = "已清空"
                load()
            } catch (e: UnauthorizedException) {
                onUnauthorized()
            } catch (e: Exception) {
                notice = "失败: ${e.message}"
            }
        }
    }
}

class TasksVMFactory(private val api: Api) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = TasksViewModel(api) as T
}

private val statusLabel = mapOf(
    "queued" to "已加入队列",
    "running" to "进行中",
    "done" to "完成",
    "failed" to "失败",
    "cancelled" to "已取消",
)

@Composable
fun TasksPane(vm: TasksViewModel) {
    LaunchedEffect(Unit) { vm.load() }
    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { vm.load() }) { Text("🔄 刷新", color = Blue) }
            TextButton(onClick = { vm.clearDone() }) { Text("🧹 清空已完成", color = Blue) }
        }
        Spacer(Modifier.height(8.dp))
        if (vm.tasks.isEmpty()) {
            Text("暂无备份任务", color = Color.Gray, fontSize = 14.sp)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(vm.tasks, key = { it.sha256 }) { t ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F7FA)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(t.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                Text(
                                    statusLabel[t.status] ?: t.status,
                                    color = when (t.status) {
                                        "done" -> Color(0xFF2E7D32)
                                        "failed" -> Color(0xFFC62828)
                                        "running", "queued" -> Blue
                                        else -> Color.Gray
                                    },
                                    fontSize = 13.sp,
                                )
                            }
                            if (t.detail.isNotEmpty()) {
                                Text(t.detail, fontSize = 13.sp, color = Color.Gray)
                            }
                            Text(
                                SimpleDateFormat("yyyy/MM/dd HH:mm:ss", Locale.CHINA).format(Date(t.updatedAt)),
                                fontSize = 12.sp, color = Color.Gray,
                            )
                            if (t.status == "queued" || t.status == "running") {
                                Button(
                                    onClick = { vm.cancel(t.sha256) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                                    modifier = Modifier.padding(top = 4.dp),
                                ) { Text("✖ 取消", fontSize = 13.sp) }
                            }
                        }
                    }
                }
            }
        }
        vm.notice?.let {
            Text(it, color = Blue, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        }
    }
}
