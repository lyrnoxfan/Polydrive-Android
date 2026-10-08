package com.lyrnox.polydrive

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.lyrnox.polydrive.data.Api
import com.lyrnox.polydrive.data.Session
import com.lyrnox.polydrive.ui.theme.GradientBackground
import com.lyrnox.polydrive.ui.LoginScreen
import com.lyrnox.polydrive.ui.MainScreen
import com.lyrnox.polydrive.ui.theme.Blue
import com.lyrnox.polydrive.ui.theme.PolydriveTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PolydriveTheme {
                val ctx = LocalContext.current
                val session = remember { Session(ctx.applicationContext) }
                var api by remember { mutableStateOf<Api?>(null) }
                var checking by remember { mutableStateOf(true) }

                // 启动时用保存的密码自动登录
                LaunchedEffect(Unit) {
                    if (session.hasPassword) {
                        try {
                            val a = withContext(Dispatchers.IO) {
                                Api(session.serverUrl).also { it.login(session.password) }
                            }
                            api = a
                        } catch (_: Exception) {
                            // 自动登录失败则停在登录页
                        }
                    }
                    checking = false
                }

                val current = api
                when {
                    checking -> GradientBackground {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Blue)
                        }
                    }
                    current == null -> LoginScreen(session, onLoggedIn = { api = it })
                    else -> MainScreen(api = current, onLogout = {
                        session.clear()
                        api = null
                    })
                }
            }
        }
    }
}

