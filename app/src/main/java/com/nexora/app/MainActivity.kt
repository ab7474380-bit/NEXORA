package com.nexora.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val Ink = Color(0xFF080D18)
private val Panel = Color(0xFF111B2D)
private val Cyan = Color(0xFF35D7E8)
private val Muted = Color(0xFF9BAAC0)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NexoraApp() }
    }
}

@Composable
fun NexoraApp() {
    val scope = rememberCoroutineScope()
    var page by remember { mutableStateOf("welcome") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var signedInAs by remember { mutableStateOf("") }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Cyan, background = Ink, surface = Panel,
            onPrimary = Ink, onBackground = Color.White, onSurface = Color.White
        )
    ) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0xFF101D32), Ink, Color(0xFF070A12)))
            )
        ) {
            when (page) {
                "welcome" -> WelcomeScreen(
                    onLogin = { page = "login" },
                    onRegister = { page = "register" }
                )
                "login", "register" -> AuthScreen(
                    isRegister = page == "register",
                    username = username, onUsername = { username = it },
                    password = password, onPassword = { password = it },
                    displayName = displayName, onDisplayName = { displayName = it },
                    busy = busy, message = message,
                    onBack = { page = "welcome"; message = "" },
                    onSubmit = {
                        scope.launch {
                            busy = true
                            message = ""
                            try {
                                val cleanName = username.trim().lowercase()
                                val result = if (page == "register") {
                                    SupabaseApi.register(cleanName, password, displayName.trim())
                                } else {
                                    SupabaseApi.login(cleanName, password)
                                }
                                signedInAs = result
                                page = "profile"
                            } catch (e: Exception) {
                                message = e.message ?: "حدث خطأ. تحقق من الاتصال والإعدادات."
                            } finally { busy = false }
                        }
                    }
                )
                "profile" -> ProfileSetupScreen(
                    username = signedInAs,
                    displayName = displayName,
                    onDisplayName = { displayName = it },
                    bio = bio,
                    onBio = { bio = it },
                    busy = busy,
                    message = message,
                    onSave = {
                        scope.launch {
                            busy = true
                            message = ""
                            try {
                                SupabaseApi.updateProfile(displayName.trim(), bio.trim())
                                message = "تم حفظ بيانات الملف الشخصي."
                            } catch (e: Exception) {
                                message = e.message ?: "تعذر حفظ الملف الشخصي."
                            } finally { busy = false }
                        }
                    },
                    onLogout = { SupabaseApi.clearSession(); username = ""; password = ""; page = "welcome" }
                )
            }
        }
    }
}

@Composable
private fun WelcomeScreen(onLogin: () -> Unit, onRegister: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 26.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier.size(104.dp).background(
                Brush.linearGradient(listOf(Cyan, Color(0xFF536BFF))),
                RoundedCornerShape(30.dp)
            ),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Public, null, tint = Ink, modifier = Modifier.size(58.dp))
        }
        Spacer(Modifier.height(25.dp))
        Text("NEXORA", fontSize = 38.sp, fontWeight = FontWeight.Black, letterSpacing = 5.sp)
        Text("CONNECT BEYOND LIMITS", color = Cyan, fontSize = 11.sp, letterSpacing = 2.2.sp)
        Spacer(Modifier.height(18.dp))
        Text("مساحة تواصل تجمعك بالعالم", color = Muted, fontSize = 15.sp)
        Spacer(Modifier.height(54.dp))
        PrimaryButton("إنشاء حساب جديد", onRegister)
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onLogin,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
        ) { Text("تسجيل الدخول", fontWeight = FontWeight.SemiBold) }
        Spacer(Modifier.height(26.dp))
        Text("نسخة التأسيس 0.1.0", color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun AuthScreen(
    isRegister: Boolean,
    username: String, onUsername: (String) -> Unit,
    password: String, onPassword: (String) -> Unit,
    displayName: String, onDisplayName: (String) -> Unit,
    busy: Boolean, message: String,
    onBack: () -> Unit, onSubmit: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "رجوع", tint = Color.White) }
        Spacer(Modifier.height(18.dp))
        Text(if (isRegister) "انضم إلى NEXORA" else "مرحباً بعودتك", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text(
            if (isRegister) "أنشئ هويتك وابدأ التواصل." else "سجّل الدخول باستخدام اسم المستخدم.",
            color = Muted, modifier = Modifier.padding(top = 8.dp, bottom = 28.dp)
        )
        if (isRegister) {
            NexoraField("الاسم الظاهر", displayName, onDisplayName, leading = {
                Icon(Icons.Default.Person, null, tint = Muted)
            })
            Spacer(Modifier.height(13.dp))
        }
        NexoraField("اسم المستخدم (بدون @)", username, onUsername, leading = {
            Text("@", color = Cyan, fontWeight = FontWeight.Bold)
        })
        Spacer(Modifier.height(13.dp))
        NexoraField("كلمة المرور", password, onPassword, secret = true, leading = {
            Icon(Icons.Default.Lock, null, tint = Muted)
        })
        if (isRegister) {
            Text("3 أحرف على الأقل لاسم المستخدم، وكلمة مرور من 8 أحرف على الأقل.", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 9.dp))
        }
        if (message.isNotBlank()) {
            Text(message, color = Color(0xFFFF9A9A), fontSize = 13.sp, modifier = Modifier.padding(top = 16.dp))
        }
        Spacer(Modifier.height(25.dp))
        PrimaryButton(if (busy) "يرجى الانتظار..." else if (isRegister) "إنشاء الحساب" else "دخول", onSubmit, enabled = !busy)
    }
}

@Composable
private fun ProfileSetupScreen(
    username: String, displayName: String, onDisplayName: (String) -> Unit,
    bio: String, onBio: (String) -> Unit, busy: Boolean, message: String,
    onSave: () -> Unit, onLogout: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(34.dp))
        Box(
            Modifier.size(104.dp).background(Panel, RoundedCornerShape(36.dp)),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Default.Person, null, tint = Cyan, modifier = Modifier.size(54.dp)) }
        Spacer(Modifier.height(16.dp))
        Text("ملفك الشخصي", fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text("@$username", color = Cyan, fontSize = 14.sp)
        Spacer(Modifier.height(30.dp))
        NexoraField("الاسم الظاهر", displayName, onDisplayName)
        Spacer(Modifier.height(14.dp))
        NexoraField("نبذة عنك", bio, onBio, singleLine = false)
        Spacer(Modifier.height(10.dp))
        Text("الصورة الشخصية والغلاف ورفع الصور ستضاف في المرحلة التالية.", color = Muted, fontSize = 12.sp)
        if (message.isNotBlank()) Text(message, color = Cyan, modifier = Modifier.padding(top = 14.dp))
        Spacer(Modifier.height(22.dp))
        PrimaryButton(if (busy) "جارٍ الحفظ..." else "حفظ الملف الشخصي", onSave, enabled = !busy)
        TextButton(onClick = onLogout) { Text("تسجيل الخروج", color = Muted) }
    }
}

@Composable
private fun NexoraField(
    label: String, value: String, onValue: (String) -> Unit,
    secret: Boolean = false, singleLine: Boolean = true,
    leading: (@Composable () -> Unit)? = null
) {
    OutlinedTextField(
        value = value, onValueChange = onValue, label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = singleLine,
        leadingIcon = leading,
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = if (secret) KeyboardOptions(keyboardType = KeyboardType.Password) else KeyboardOptions.Default,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Cyan, unfocusedBorderColor = Color(0xFF34435A),
            focusedLabelColor = Cyan, cursorColor = Cyan
        )
    )
}

@Composable
private fun PrimaryButton(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    Button(
        onClick = onClick, enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Ink)
    ) { Text(text, fontWeight = FontWeight.Bold) }
}

