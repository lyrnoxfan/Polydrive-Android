package com.lyrnox.polydrive.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lyrnox.polydrive.data.Api
import com.lyrnox.polydrive.data.Session
import com.lyrnox.polydrive.data.UnauthorizedException
import com.lyrnox.polydrive.ui.theme.Blue
import com.lyrnox.polydrive.ui.theme.GlassCard
import com.lyrnox.polydrive.ui.theme.GradientBackground
import com.lyrnox.polydrive.ui.theme.Sub
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LoginScreen(session: Session, onLoggedIn: (Api) -> Unit) {
    var server by remember { mutableStateOf(session.serverUrl) }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    fun doLogin() {
        if (busy || password.isEmpty()) return
        busy = true
        err = ""
        scope.launch {
            try {
                val s = server.trim().trimEnd('/').ifBlank { Session.DEFAULT_SERVER }
                val api = withContext(Dispatchers.IO) {
                    Api(s).also { it.login(password) }
                }
                session.serverUrl = s
                session.password = password
                onLoggedIn(api)
            } catch (e: UnauthorizedException) {
                err = "密码错误"
            } catch (e: Exception) {
                err = "登录失败: ${e.message}"
            } finally {
                busy = false
            }
        }
    }

    GradientBackground {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(110.dp))
            GlassCard(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                Column(
                    Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier.size(72.dp).clip(RoundedCornerShape(22.dp))
                            .background(
                                androidx.compose.ui.graphics.Brush.linearGradient(
                                    listOf(Color(0xFF60A5FA), Blue),
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("P", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("polydrive", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text("输入密码进入你的云盘", color = Sub, fontSize = 13.sp)
                    Spacer(Modifier.height(18.dp))
                    OutlinedTextField(
                        value = server,
                        onValueChange = { server = it },
                        label = { Text("服务器地址") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("密码") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { doLogin() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = ::doLogin,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Blue),
                    ) {
                        if (busy) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(22.dp))
                        else Text("进入", fontSize = 16.sp)
                    }
                    if (err.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text(err, color = Color(0xFFDC2626), fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

