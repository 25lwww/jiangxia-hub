package edu.fjjxu.hub

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

/** 我的页三个跳转板块共用的页面：权限设置 / 关于与开源致谢 / 声明与隐私边界 */
class HubInfoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val page = intent.getStringExtra("page") ?: "permissions"
        setContent { HubInfoScreen(page) { finish() } }
    }
}

@Composable
private fun HubInfoScreen(page: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val plan = remember { PlanStore.load(ctx) }
    val dark = when (plan.theme) { 1 -> true; 2 -> false; else -> isSystemInDarkTheme() }
    val bg = if (dark) Color(0xFF131821) else Color(0xFFF8F9FC)
    val surface = if (dark) Color(0xFF202733) else Color.White
    val fg = if (dark) Color(0xFFF2F4F8) else Color(0xFF202634)
    val secondary = if (dark) Color(0xFFB4BECC) else Color(0xFF747D8D)
    val accent = Color(0xFF5577D8)
    val lifecycleOwner = LocalLifecycleOwner.current
    var tick by remember { mutableStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    val _tick = tick

    var updatePrompt by remember { mutableStateOf<UpdateInfo?>(null) }
    val activity = ctx as? Activity

    val scheme = if (dark) darkColorScheme(primary = Color(0xFF9DB4FF), secondary = Color(0xFFB6C3E0), background = bg, surface = surface, onBackground = fg, onSurface = fg)
    else lightColorScheme(primary = accent, secondary = Color(0xFF6483DC), background = bg, surface = surface, onBackground = fg, onSurface = fg)
    MaterialTheme(colorScheme = scheme) {
    Column(
        Modifier.fillMaxSize().background(bg).statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ 返回", fontSize = 15.sp, color = accent) }
            Text(
                when (page) { "about" -> "关于与开源致谢"; "privacy" -> "声明与隐私边界"; else -> "权限设置" },
                Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 17.sp, color = fg
            )
        }
        Spacer(Modifier.height(4.dp))
        when (page) {
            "about" -> if (activity != null) AboutContent(activity, fg, secondary, surface) { updatePrompt = it }
            "privacy" -> PrivacyContent(fg, secondary, surface)
            else -> PermissionContent(ctx, fg, secondary, surface, accent, tick) { tick++ }
        }
        Spacer(Modifier.height(24.dp))
    }
    }

    updatePrompt?.let { u ->
        AlertDialog(
            onDismissRequest = { updatePrompt = null },
            title = { Text("发现新版本 ${u.version}") },
            text = { Text(u.notes.ifBlank { "建议更新到最新版本" }) },
            confirmButton = {
                TextButton(onClick = {
                    if (u.url.isNotBlank()) runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u.url))) }
                    updatePrompt = null
                }) { Text("浏览器打开") }
            },
            dismissButton = { TextButton(onClick = { updatePrompt = null }) { Text("稍后") } }
        )
    }
}

@Composable
private fun PermissionCard(
    title: String, status: Boolean, desc: String, actionLabel: String,
    fg: Color, secondary: Color, surface: Color, accent: Color, onAction: () -> Unit
) {
    Surface(shape = RoundedCornerShape(21.dp), color = surface) {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), fontWeight = FontWeight.Bold, color = fg, fontSize = 15.sp)
                Text(if (status) "已开启" else "未开启", fontSize = 12.sp, color = if (status) Color(0xFF4C9875) else MaterialTheme.colorScheme.error)
            }
            Text(desc, fontSize = 12.sp, color = secondary, lineHeight = 18.sp)
            OutlinedButton(onClick = onAction, enabled = !status, colors = ButtonDefaults.outlinedButtonColors(contentColor = accent)) { Text(actionLabel, fontSize = 13.sp) }
        }
    }
}

@Composable
private fun PermissionContent(ctx: Context, fg: Color, secondary: Color, surface: Color, accent: Color, tick: Int, onRefresh: () -> Unit) {
    val _tick = tick
    val pkg = ctx.packageName
    val notifOk = NotificationManagerCompat.from(ctx).areNotificationsEnabled()
    val exactOk = Build.VERSION.SDK_INT < 31 || (ctx.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() ?: true)
    val batteryOk = ctx.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(pkg) ?: false
    val keepOn = KeepAliveService.enabled(ctx)
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onRefresh() }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "为了让课程提醒在后台也能准点到达，请按需开启以下权限。所有权限都由你手动控制，可随时在此关闭。",
            fontSize = 12.sp, color = secondary, lineHeight = 18.sp
        )

        PermissionCard(
            "通知权限", notifOk,
            "用于课程提醒、前晚汇总以及后台常驻通知。没有它系统不会显示任何通知。",
            "去开启", fg, secondary, surface, accent
        ) {
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            else runCatching {
                ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg))
            }
        }

        PermissionCard(
            "精确闹钟（闹钟和提醒）", exactOk,
            "Android 12+ 需要此权限才能使用精确闹钟，在 Doze 省电模式下也能准点触发提醒；未开启时会退回近似闹钟，可能延迟几分钟。",
            "去开启", fg, secondary, surface, accent
        ) {
            runCatching { ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$pkg"))) }
        }

        PermissionCard(
            "忽略电池优化", batteryOk,
            "允许应用在后台不受省电策略限制，避免系统休眠时延迟或取消提醒闹钟。",
            "去开启", fg, secondary, surface, accent
        ) {
            val ok = runCatching {
                ctx.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$pkg")))
            }.isSuccess
            if (!ok) runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))) }
        }

        // 后台常驻（参考 GKD 的 specialUse 前台服务保活）
        Surface(shape = RoundedCornerShape(21.dp), color = surface) {
            Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("后台常驻（推荐）", Modifier.weight(1f), fontWeight = FontWeight.Bold, color = fg, fontSize = 15.sp)
                    Text(if (keepOn) "运行中" else "未开启", fontSize = 12.sp, color = if (keepOn) Color(0xFF4C9875) else secondary)
                }
                Text(
                    "参考 GKD 的保活思路：开启一个 specialUse 类型的前台服务，仅维持一条低优先级常驻通知与课程提醒闹钟，不轮询、不持 WakeLock。" +
                        "软件后台静默低耗电运行，几乎不影响系统运行与电池续航；可随时在此停止。",
                    fontSize = 12.sp, color = secondary, lineHeight = 18.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (keepOn) {
                        OutlinedButton(onClick = { KeepAliveService.stop(ctx); onRefresh() }, colors = ButtonDefaults.outlinedButtonColors(contentColor = accent)) { Text("停止常驻", fontSize = 13.sp) }
                    } else {
                        OutlinedButton(onClick = {
                            if (Build.VERSION.SDK_INT >= 33 &&
                                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            else { KeepAliveService.start(ctx); onRefresh() }
                        }, colors = ButtonDefaults.outlinedButtonColors(contentColor = accent)) { Text("开启常驻", fontSize = 13.sp) }
                    }
                }
            }
        }

        PermissionCard(
            "自启动 / 后台运行", false,
            "部分国产系统（如小米、OPPO、vivo）在清理后台时会限制闹钟与广播唤醒。建议在“应用详情 → 电池 / 自启动”中允许本应用后台运行；若系统强行停止应用，需要重新打开一次本应用以恢复闹钟。",
            "打开应用详情", fg, secondary, surface, accent
        ) {
            runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))) }
        }
    }
}
