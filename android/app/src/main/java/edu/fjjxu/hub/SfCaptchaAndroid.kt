package edu.fjjxu.hub

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.json.JSONObject

/** 顺丰极验滑块（PalmZZU sf_geetest.html），完成后返回极验四件套。 */
@SuppressLint("SetJavaScriptEnabled")
@Composable fun SfCaptchaDialog(onDismiss: () -> Unit, onPayload: (Map<String, String>) -> Unit) {
    var status by remember { mutableStateOf("正在加载验证，请稍候…") }
    var web by remember { mutableStateOf<WebView?>(null) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth(0.9f).padding(16.dp)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("顺丰安全验证", style = MaterialTheme.typography.titleMedium)
                Text(status, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                AndroidView(modifier = Modifier.fillMaxWidth().height(440.dp), factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        settings.userAgentString = "Mozilla/5.0 (Linux; Android 10; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) { status = "请完成滑块验证" }
                        }
                        addJavascriptInterface(object {
                            @JavascriptInterface fun onCaptcha(raw: String) {
                                Handler(Looper.getMainLooper()).post {
                                    runCatching {
                                        val o = JSONObject(raw)
                                        if (o.has("error")) { status = "验证失败：${o.optString("error")}"; return@runCatching }
                                        val payload = mapOf(
                                            "lot_number" to o.optString("lot_number"),
                                            "captcha_output" to o.optString("captcha_output"),
                                            "pass_token" to o.optString("pass_token"),
                                            "gen_time" to o.optString("gen_time")
                                        )
                                        if (payload.values.all { it.isNotBlank() }) { onPayload(payload); onDismiss() }
                                        else status = "验证结果缺失，请重试"
                                    }.onFailure { status = "验证失败：${it.message}" }
                                }
                            }
                        }, "AndroidCaptcha")
                        loadUrl("file:///android_asset/sf_geetest.html")
                        web = this
                    }
                })
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { onDismiss() }) { Text("取消") }
                }
            }
        }
    }
}
