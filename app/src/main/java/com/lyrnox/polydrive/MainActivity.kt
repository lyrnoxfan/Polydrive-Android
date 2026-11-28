package com.lyrnox.polydrive

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.lyrnox.polydrive.data.Api
import com.lyrnox.polydrive.ui.MainScreen
import com.lyrnox.polydrive.ui.theme.Blue
import com.lyrnox.polydrive.ui.theme.GradientBackground
import com.lyrnox.polydrive.ui.theme.PolydriveTheme
import com.lyrnox.polydrive.ui.theme.Sub
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PolydriveTheme {
                // 复用同一个 Api 实例（同一个 CookieJar）：MainScreen 里的 ViewModel 会随
                // Activity 的 ViewModelStore 保留，若每次重试都新建 Api，重登后 ViewModel 仍旧
                // 抓着旧 Api（旧会话），导致 401 后「重试」永远拿不到新会话。复用同一实例即可。
                val apiClient = remember { Api(BuildConfig.PD_SERVER) }
                var api by remember { mutableStateOf<Api?>(null) }
                var err by remember { mutableStateOf<String?>(null) }
                var attempt by remember { mutableIntStateOf(0) }

                // 内置服务器地址和密码，开机直连（用户要求免登录）
                LaunchedEffect(attempt) {
                    err = null
                    try {
                        withContext(Dispatchers.IO) { apiClient.login(BuildConfig.PD_PASSWORD) }
                        api = apiClient
                    } catch (e: Exception) {
                        err = "连接失败: ${e.message}"
                    }
                }

                // 401（服务端改密码）→ 回到错误页，可重试
                fun onUnauthorized() {
                    api = null
                    err = "会话失效，请重试"
                }

                val current = api
                when {
                    current != null -> MainScreen(api = current, onUnauthorized = ::onUnauthorized)
                    err != null -> GradientBackground {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(32.dp),
                            ) {
                                Text(err ?: "", color = Color(0xFFDC2626))
                                Spacer(Modifier.height(8.dp))
                                Text("请检查网络或服务端状态", color = Sub)
                                Spacer(Modifier.height(16.dp))
                                Button(onClick = { attempt++ }) { Text("重试") }
                            }
                        }
                    }
                    else -> GradientBackground {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Blue)
                        }
                    }
                }
            }
        }
    }
}
